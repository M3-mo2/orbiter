# Parity audit against the reference timeline

The evidence for this audit is the 87-file extraction in `/home/zerops/ref-km/` and the
measured values already recorded in `docs/analysis/timeline.md`. No file from that
extraction is copied here; each claim names the reference file it came from.

Android platform animation constants are quoted with their platform names:
`config_shortAnimTime` is 200 ms, `config_mediumAnimTime` is 400 ms and
`config_longAnimTime` is 500 ms.

## 1. Animation inventory

Library defaults are excluded from the table as instructed: `abc_*` (AppCompat),
`design_*` / `mtrl_*` (Material), and `btn_*` (checkbox/radio). `ucrop_*` is the crop
library's loader and is likewise not editor chrome. Where an animation resource omits
an interpolator, the Android view-animation default (accelerate–decelerate) applies.

| Reference resource | Element it animates | Duration | Interpolator | Direction |
|---|---|---:|---|---|
| `browser_slide_down.xml` | asset/effect browser body | 200 ms (`config_shortAnimTime`) | accelerate | enters from above, Y `-100%` → `0` |
| `browser_slide_up.xml` | asset/effect browser body | 200 ms (`config_shortAnimTime`) | accelerate | leaves upward, Y `0` → `-100%` |
| `fade_in.xml` | generic content | 500 ms (`config_longAnimTime`) | accelerate | alpha `0` → `1`, no translation |
| `fade_in_short.xml` | short-lived chrome | 200 ms | accelerate | alpha `0` → `1`, no translation |
| `fade_out.xml` | generic content | 200 ms | accelerate | alpha `1` → `0`, no translation; `fillAfter=true` |
| `fragment_fast_out_extra_slow_in.xml` | fragment transition timing | n/a (interpolator resource) | custom path: fast out, extra-slow in | timing only |
| `fui_slide_in_right.xml` | full-screen UI fragment | 400 ms (`config_mediumAnimTime`) | default accelerate–decelerate | enters from right, X `100%p` → `0` |
| `fui_slide_out_left.xml` | full-screen UI fragment | 400 ms (`config_mediumAnimTime`) | default accelerate–decelerate | leaves to left, X `0` → `-100%p` |
| `nav_default_enter_anim.xml` | navigation destination (enter) | `config_navAnimTime` (not in extraction; 300 ms is the usual nav default — guess) | linear | alpha `0` → `1` |
| `nav_default_exit_anim.xml` | navigation destination (exit) | `config_navAnimTime` (same guess) | linear | alpha `1` → `0` |
| `nav_default_pop_enter_anim.xml` | navigation destination (pop enter) | `config_navAnimTime` (same guess) | linear | alpha `0` → `1` |
| `nav_default_pop_exit_anim.xml` | navigation destination (pop exit) | `config_navAnimTime` (same guess) | linear | alpha `1` → `0` |
| `option_panel_fade_in.xml` | right-hand options panel | 200 ms (`config_shortAnimTime`) | accelerate | alpha `0` → `1` |
| `option_panel_fade_out.xml` | right-hand options panel | 200 ms (`config_shortAnimTime`) | decelerate | alpha `1` → `0` |
| `option_panel_slide_in.xml` | right-hand options panel | 200 ms (`config_shortAnimTime`) | accelerate | enters from right, X `100%p` → `0` |
| `option_panel_slide_out.xml` | right-hand options panel | 200 ms (`config_shortAnimTime`) | decelerate | leaves to right, X `0` → `100%p` |
| `slide_hold.xml` | bottom/top bar hold frame | 350 ms | decelerate | no movement, Y `0` → `0` (a timing spacer) |
| `slide_in_bottom.xml` | bottom tray/sheet | 350 ms | decelerate | enters from below, Y `100%` → `0` |
| `slide_out_bottom.xml` | bottom tray/sheet | 350 ms | decelerate | leaves downward, Y `0` → `100%` |
| `slide_in_top.xml` | top bar | 350 ms | decelerate | enters from above, Y `-100%` → `0` |
| `slide_out_top.xml` | top bar | 350 ms | decelerate | leaves upward, Y `0` → `-100%` |
| `slide_in_right.xml` | shared slide helper | 400 ms (`config_mediumAnimTime`) | default accelerate–decelerate | enters from right, X `100%p` → `0` |
| `slide_out_right.xml` | shared slide helper | 400 ms (`config_mediumAnimTime`) | default accelerate–decelerate | leaves to right, X `0` → `100%p` |
| `slide_out_left.xml` | shared slide helper | n/a | n/a | no-op (`<x />`) |

The editor-level timing pattern is therefore: **200 ms for panel fades/slides**,
**350 ms for the top and bottom bars**, and **400 ms for a full destination slide**.

## 2. Layout structure

### `project_editor_timeline.xml`

```
RoundedFrameLayout (rfCornerRadius = 2dp, fill × fill)
├── TimelineView (fill × fill)                      the entire drawing surface
└── FrameLayout (fill × 16dp)                       bookmark overlay strip
    └── View (70dp × fill, gravity = center)        the bookmark marker
```

The important fact is the absence of a child list, recycler or per-clip view. The
timeline is one `TimelineView`; the 16 dp strip and the 70 dp marker are the only
siblings.

### `timeline_track.xml`

```
RelativeLayout (wrap × wrap, background = timeline_track_bg)
└── (no children)
```

A track is a background only. The rows themselves are painted by the surface, which is
consistent with `project_editor_timeline.xml` having no track children.

### `timeline_item_secondary.xml` (video/image secondary clip)

```
CardView (fill × fill, cardCornerRadius = timeline3_itemCornerRadius, elevation = 0)
└── TimelineItemLayout (fill × fill)
    ├── ClipThumbView (fill × fill)                       thumbnail strip
    ├── View (fill × fill, background = clip_border)      ​1 px-style border overlay
    ├── RelativeLayout clip_info_holder (wrap × fill,
    │     margin = clip_icon_margin_lr, aligned left)
    │   ├── ImageView clip_type_icon (wrap × wrap)        kind icon
    │   ├── TextView clip_label (12sp, single line)       e.g. speed label
    │   └── ImageView pin_icon (wrap × wrap, aligned right) pinned marker
    └── KeyFrameDrawingView (fill × fill, gone)           keyframe overlay
```

### `timeline_item_secondary_*.xml`

Every variant keeps the same skeleton. The differences are the thumbnail background
kind colour and the optional drawing overlays:

| File | Thumbnail background | Extra overlays |
|---|---|---|
| `timeline_item_secondary_audio.xml` | `audioclip_music_bg` | `PCMDrawingView`, `OverLimitView`, `KeyFrameDrawingView` |
| `timeline_item_secondary_bgm.xml` | `audioclip_other_bg` | `PCMDrawingView`, `OverLimitView`, `KeyFrameDrawingView` |
| `timeline_item_secondary_voice.xml` | `audioclip_voicerec_bg` | `PCMDrawingView`, `OverLimitView`, `KeyFrameDrawingView` |
| `timeline_item_secondary_effectlayer.xml` | `layer_effect` | `KeyFrameDrawingView` |
| `timeline_item_secondary_handwriting.xml` | `layer_handwriting` | `KeyFrameDrawingView` |
| `timeline_item_secondary_imagelayer.xml` | `layer_image` | `KeyFrameDrawingView` |
| `timeline_item_secondary_sticker.xml` | `layer_sticker` | `KeyFrameDrawingView` |
| `timeline_item_secondary_textlayer.xml` | `layer_text` | `KeyFrameDrawingView` |
| `timeline_item_secondary_videolayer.xml` | `layer_text` (layer video reuses the text colour) | `OverLimitView`, `KeyFrameDrawingView` |

### `timeline_item_transition.xml`

```
TransitionRangeView (fill × fill,
    imgSrc = bg_transition_range,
    paddingHorizontal = timeline_clip_item_height)
└── TransitionIconView (18.5dp × 18.5dp, gravity = center,
        background = bg_timeline_transition_icon,
        src = ic_timeline_transition)
```

The transition is a small centred icon inside a range whose horizontal padding is the
clip height, not a full clip block.

## 3. Motion behaviours inferred

**Certain (read directly from the layout or animation resources):**

- The timeline container has 2 dp rounded corners and a 16 dp bookmark strip with a
  centred 70 dp marker (`project_editor_timeline.xml`).
- The timeline is one drawing surface; clips are not list items
  (`project_editor_timeline.xml`).
- Clip cards use the 4 dp `timeline3_itemCornerRadius`, zero elevation, a full-bleed
  thumbnail, a border overlay, and a left-aligned info holder
  (`timeline_item_secondary*.xml`).
- Transition ranges use an 18.5 dp centred icon and clip-height horizontal padding
  (`timeline_item_transition.xml`).
- The right-hand options panel enters from the right in 200 ms accelerating, and leaves
  to the right in 200 ms decelerating (`option_panel_slide_in/out.xml`,
  `option_panel_fade_in/out.xml`).
- Bottom bars/sheets enter from below and leave downward over 350 ms with a decelerating
  curve (`slide_in_bottom.xml`, `slide_out_bottom.xml`).
- Top bars enter from above and leave upward over 350 ms with a decelerating curve
  (`slide_in_top.xml`, `slide_out_top.xml`).
- Short fades are 200 ms accelerating (`fade_in_short.xml`, `fade_out.xml`); the long
  fade is 500 ms accelerating (`fade_in.xml`).
- The browser body slides down in and up out over 200 ms accelerating
  (`browser_slide_down.xml`, `browser_slide_up.xml`).

**Guesses (consistent with the files, not proven by them):**

- The 70 dp bookmark is the grab/centre marker for the playhead rather than a
  project bookmark (guess; the id says `bookmark`, but a fixed 16 dp strip at the very
  top of a timeline is where a scrub marker normally lives).
- `slide_in_top/out_top` is bound to the editor's top action bar (guess from naming and
  direction; no fragment/nav graph in the extracted set names the binding).
- `slide_in_bottom/out_bottom` is the tool tray and `option_panel_*` is the right-side
  options panel (guess from the layout: the tray is at the bottom, the options panel is
  constrained to the right edge in `project_editor_fragment.xml`).
- `fragment_fast_out_extra_slow_in` is the editor's fragment-replace timing (guess; it is
  a path interpolator with no consumer in the extracted files).
- A selected clip's handles fade in rather than appear (guess from the presence of short
  fade resources and the absence of a pop/scale resource; the exact handle binding is
  not in the extracted set).
- Pinch zoom pivots about the playhead rather than the viewport centre (guess from the
  one-surface architecture; the XML does not encode the pivot).

## 4. Gap list

One line per behaviour ORBITER does not do today:

- The timeline is a column of per-clip composables, not one canvas; there is no single
  gesture owner (`EditorTimeline.kt`).
- There is no 2 dp rounded frame around the whole timeline.
- There is no 16 dp / 70 dp bookmark marker strip.
- Scrolling is a translated viewport, not a `scrollPx` applied while drawing content.
- The playhead is not pinned to the viewport centre; it moves with its time.
- Pinch zoom is not anchored to the playhead; it changes `pixelsPerSecond` and then
  lets the viewport stay where it was.
- There is no gesture-priority arbiter (playhead → selected trim edge → clip body →
  pan); separate `pointerInput` blocks compete.
- Trim handles pop into existence instead of fading in.
- Clip bodies are text-only; there is no thumbnail-strip placeholder.
- There are no per-kind drawing overlays (PCM waveform, keyframes, over-limit).
- Selection uses a Compose `border` on a child view, not a canvas-drawn inset border.
- Rows are drawn by child `Box` backgrounds rather than as the first pass of the
  canvas.
- The ruler is a separate sibling above the rows, not the last drawing pass on top.
- The editor is entered with a hard composable swap, not a slide.
- The tool tray is always present; it neither enters nor leaves.
- There is no bottom-sheet/options-panel surface with the reference's enter/exit
  motion.
- The right-hand options panel motion (200 ms slide/fade) has no equivalent.
- The top-bar slide (350 ms) has no equivalent.
- The browser slide (200 ms from above) has no equivalent.
- Transition ranges are not drawn at all, so their range/icon geometry is absent.
- There is no `fragment_fast_out_extra_slow_in`-style destination timing.

## Verdict: list or single surface?

A list-based timeline is not salvageable at reference parity. The decisive evidence is
`project_editor_timeline.xml`: its only children are one `TimelineView` and a 16 dp
bookmark strip. There is no `RecyclerView`, no adapter, no per-track or per-clip view;
`timeline_track.xml` is an empty `RelativeLayout` with only a background, so the rows
and clips cannot be views at all. A `LazyRow`/recycler necessarily gives every clip its
own view, its own animation and its own scroll owner, which is exactly why the current
editor's drags fight its scroll. The reference is coherent only as one surface: one
coordinate system (`scrollPx` applied in the draw phase), one playhead that all content
moves under, one gesture arbiter, and one draw order (rows, clips, content, handles,
playhead, ruler). Matching the motion therefore requires rebuilding on one canvas; the
old composable timeline should be deleted rather than kept alongside the new one.
