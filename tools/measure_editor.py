#!/usr/bin/env python3
"""Measure a rendered editor screenshot against the reference's numbers.

The reference values below are read out of the shipped `res/values/dimens.xml` and
`res/values/colors.xml`; the comment on each line names the resource. The script reports a
mismatch in dp or in hex so a layout error is a number, not an opinion.

Usage:  python3 tools/measure_editor.py <screenshot.png> [--density 2]
"""
import sys
from collections import Counter

from PIL import Image

# name -> (reference dp, resource in the shipped app)
ROWS_DP = 36.0          # timeline_layer_item_height
ACTION_BAR_DP = 46.0    # project_editor_action_bars layout_width
OPTION_HEIGHT_DP = 212.0  # editor_option_height
OPTION_WIDTH_DP = 190.0   # editor_option_width
SPINNER_DP = 56.0       # project_editor_main_preview duration spinner
TIMESCALE_DP = 20.0     # timeline_timescale_height

COLOURS = {
    "timeline_bg": 0x1F212A,        # timeline_bg_color
    "row_even": 0x252730,           # timeline_track_even_bg
    "row_odd": 0x1E212A,            # timeline_track_odd_bg
    "preview_bg": 0x282A34,         # project_editor_main_preview_container background
    "spinner_bg": 0x1D1C26,         # duration_spinner_bg
    "action_bar_bg": 0x383E49,      # km_slate_medium
    "panel_bg": 0x1A1A26,           # km5_1a1a26 / pedit
}


def hexc(rgb):
    return (rgb[0] << 16) | (rgb[1] << 8) | rgb[2]


def bands(im, density):
    """Vertical bands of a stable dominant colour, in dp."""
    w, h = im.size
    out = []
    prev = None
    start = 0
    for y in range(0, h):
        row = [im.getpixel((x, y)) for x in range(0, w, 24)]
        c = Counter(row).most_common(1)[0][0]
        if prev is None:
            prev, start = c, y
        elif c != prev:
            if y - start >= 8:
                out.append((start / density, y / density, prev, y - start))
            prev, start = c, y
    if h - start >= 8:
        out.append((start / density, h / density, prev, h - start))
    return out


def main():
    path = sys.argv[1]
    density = 2.0
    if "--density" in sys.argv:
        density = float(sys.argv[sys.argv.index("--density") + 1])

    im = Image.open(path).convert("RGB")
    w, h = im.size
    print(f"{path}  {w}x{h}px  density {density}  -> {w / density:.0f}x{h / density:.0f}dp\n")

    print("bands (dp)")
    for a, b, c, px in bands(im, density):
        print(f"  {a:>6.1f} - {b:>6.1f}  {b - a:>6.1f}dp  #{hexc(c):06X}")

    print("\ncolours present")
    small = im.resize((200, 100))
    counts = Counter(hexc(p) for p in small.getdata())
    for name, ref in COLOURS.items():
        hit = counts.get(ref, 0)
        nearest = min(counts, key=lambda c: sum(abs(((c >> s) & 255) - ((ref >> s) & 255)) for s in (16, 8, 0)))
        print(f"  {name:<14} #{ref:06X}  {'FOUND' if hit else 'missing':<8} {hit:>4} px   nearest #{nearest:06X} ({counts[nearest]} px)")

    print("\nmeasured heights vs reference (dp)")
    measured = [(round(b - a, 1), f"#{hexc(c):06X}") for a, b, c, _ in bands(im, density)]
    checks = [
        ("row height", ROWS_DP),
        ("action bar", ACTION_BAR_DP),
        ("options panel (portrait)", OPTION_HEIGHT_DP),
        ("options panel (landscape)", OPTION_WIDTH_DP),
        ("duration spinner", SPINNER_DP),
        ("timescale", TIMESCALE_DP),
    ]
    for label, ref in checks:
        close = [m for m, _ in measured if abs(m - ref) <= 1.5]
        print(f"  {label:<28} {ref:>6.1f}  {'OK' if close else 'not found'}")


if __name__ == "__main__":
    main()
