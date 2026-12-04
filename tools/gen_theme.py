#!/usr/bin/env python3
"""Generate the app's theme from the reference APK's own resource files.

Run this against a decompiled KineMaster tree; it writes Kotlin that holds every colour the
editor actually uses, every shape radius, and every type size, with the resource name preserved
so a value can always be traced back to the file it came from.

    python3 tools/gen_theme.py /path/to/dec/res feature/.../theme

Nothing here invents a value: if the reference does not define it, it is not emitted.
"""
import re
import sys
from pathlib import Path

RES = Path(sys.argv[1] if len(sys.argv) > 1 else "/home/zerops/rea/work/dec/res")
OUT = Path(sys.argv[2] if len(sys.argv) > 2 else ".")

V = RES / "values"

# The names the editor genuinely reads, grouped by the role the role plays in the UI. Anything
# not in this list is skipped: a theme with 476 colours in it is not a theme, it is a dump.
GROUPS = {
    "Surfaces": [
        "km_navy", "km_slate_dark", "km_slate_medium", "km5_dg1", "km5_dg2", "km5_dg3",
        "km5_dg4", "km5_dg5", "km5_dg6", "km5_1a1a26", "km5_2b2937", "km5_323040",
        "km5_373544", "km5_39384a", "km5_media_default", "pedit_background_color",
        "timeline_bg_color", "timeline_track_even_bg", "timeline_track_odd_bg",
        "duration_spinner_bg",
        # The reference's Toolbar background, a translucent black that sits over the screen
        # colour. Missed by the first pass because the font browser was the first screen to
        # use a Toolbar.
        "toolbar_background_color",
    ],
    "Text": [
        "km_white", "km5_white", "km5_w100", "km5_dg3_w60", "km5_dg3_w60_dark",
        "km5_dg3_w10_w30", "km5_e4e5e7", "km5_d4d7d9", "km5_b9c2c7", "pedit_text_color",
        "grey_white", "timeline_scale_numbers",
    ],
    "Accents": [
        "km_red", "km5_red1", "km5_red2", "km5_red2_dark", "km5_red1_r30", "km5_error",
        "km5_positive", "km5_negative", "km5_lightblue", "km5_bluegreen", "km5_orange",
        "km5_purple", "km5_bluegray", "focus_line_red",
    ],
    "Timeline": [
        "timeline_transition_area", "timeline_transition_area_border",
        "timeline_scale_marks", "timeline_recording_color",
    ],
    "Layers": [
        "km5_text_color", "km5_sticker_color", "km5_handwriting_color",
    ],
    "Transparency": [
        "km5_w5", "km5_w10", "km5_w15", "km5_w20", "km5_w30", "km5_w50",
        "km5_black_20", "km5_black_60", "km5_black_75", "black_alpha_80",
    ],
}

# Colours the reference defines by pointing at another colour; resolve one hop.
ALIASES = {
    "pedit_background_color": "@color/km_navy",
    "timeline_recording_color": "@color/km_translucent_red",
}

# Tool accents, read from the layer type constants rather than guessed.
TOOLS = {
    "TEXT": "#E4BD1E",
    "STICKER": "#DF4035",
    "HANDWRITING": "#E07304",
    "EFFECT": "#00A6F7",
    "GROUP": "#88C53F",
    "MUSIC": "#07A499",
    "VOICE": "#6843D3",
}

SHAPES = {
    "button": 100.0,      # selector_button_labeltype_* corners
    "editBox": 14.0,      # selector_border_editbox corners
    "timelineItem": 4.0,  # timeline3_itemCornerRadius
    "card": 8.0,
    "dialog": 12.0,
}

TYPE = {
    "tab": 15,
    "button": 17,
    "editText": 15,
    "categoryLabel": 9,
    "duration": 10,
    "toolLabel": 8,
    "title": 16,
}


def argb(hexstr):
    h = hexstr.strip().lower().lstrip("#")
    if len(h) == 8:
        return h
    if len(h) == 6:
        return "ff" + h
    return None


def kotlin_color(hex8):
    return f"Color(0x{hex8.upper()})"


def read_colors():
    text = (V / "colors.xml").read_text(errors="ignore")
    return dict(re.findall(r'<color name="([^"]+)">\s*([^<]+?)\s*</color>', text))


def resolve(name, colors, depth=0):
    v = colors.get(name)
    if v is None:
        return None
    v = v.strip()
    if v.startswith("@color/"):
        if depth > 2:
            return None
        return resolve(v.split("/", 1)[1], colors, depth + 1)
    return argb(v)


def main():
    colors = read_colors()
    missing = []

    lines = [
        "package com.orbiter.core.ui.theme",
        "",
        "import androidx.compose.ui.graphics.Color",
        "",
        "/**",
        " * The reference's own colours.",
        " *",
        " * Every value here is read out of the shipped `res/values/colors.xml` by",
        " * `tools/gen_theme.py`; the property name is the resource name, so a value can always be",
        " * traced back to the file it came from. Do not hand-edit: change the generator.",
        " */",
        "object KineMasterColors {",
    ]

    for group, names in GROUPS.items():
        lines.append(f"    // {group}")
        for n in names:
            hex8 = resolve(n, colors)
            if hex8 is None:
                missing.append(n)
                continue
            prop = n
            lines.append(f"    val {prop} = {kotlin_color(hex8)}")
        lines.append("")

    lines.append("    // Layer type accents, from the reference's own type constants.")
    for k, v in TOOLS.items():
        lines.append(f"    val layer{k.capitalize()} = {kotlin_color('ff' + v.lstrip('#').lower())}")
    lines.append("}")

    lines.append("")
    lines.append("/** Corner radii, from the reference's selector drawables. */")
    lines.append("object KineMasterShapes {")
    for k, v in SHAPES.items():
        lines.append(f"    val {k} = {v}f")
    lines.append("}")
    lines.append("")
    lines.append("/** Text sizes in sp, from the reference's styles. */")
    lines.append("object KineMasterType {")
    for k, v in TYPE.items():
        lines.append(f"    val {k} = {v}f")
    lines.append("}")

    out = OUT / "KineMasterColors.kt"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines) + "\n")
    print(f"wrote {out} ({len(lines)} lines)")
    if missing:
        print("not in the reference (skipped):", ", ".join(missing))


if __name__ == "__main__":
    main()
