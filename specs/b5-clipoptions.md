Give a selected clip the reference's options panel, with the reference's own labels.

Read `docs/reference/editor-geometry.md`. The panel already exists and is placed correctly — 212
dp below the preview in portrait, 190 dp on the right in landscape. This task fills it.

**Do not run Gradle.** Own `feature/editor/EditorPanels.kt` and new files; do not touch
`MediaBrowser.kt` or `feature/home`.

## The reference's clip options

Each is a labelled row with a control, read from the reference's strings and
`option_main_menu_fragment.xml` / `option_menu_list_fragment.xml`:

| label | string in the reference | control |
|---|---|---|
| **Trim / Split** | `help_option_trim_split` | two numeric steppers for start and end, plus a Split action at the playhead |
| **Speed** | `help_option_speed_control` | a slider 0.25×–4× with 1× marked, and a Reverse toggle (`option_reverse`) |
| **Volume** | `help_option_volume` | a 0–200% slider with a mute toggle |
| **Crop** | `help_option_cropping` | a ratio chip row: Free, 16:9, 9:16, 1:1, 4:3, 3:4 |
| **Rotate / Mirroring** | `help_option_rotate` | 90° steps plus horizontal and vertical flip |
| **Color** | `help_option_color` | brightness, contrast, saturation sliders at −100…100 |
| **Filter** | `help_option_colortint` | a row of tint swatches |
| **Opacity** | `blending_opacity` | a 0–100% slider |
| **Fade** | `expression_fade` | in and out durations, 0–2000 ms |
| **Layer** | `default_menu_layer` | raise, lower, to front, to back |
| **Animation** | `help_other_animation` | a list of the reference's motion presets; only an entry that actually animates may be enabled |

Order them in that order. Only the first seven do something real this round; Opacity, Fade,
Layer and Animation may appear **disabled with the reason in a tooltip** — the reference offers
them and so must we, but a control that silently does nothing is worse than one that says it is
not ready.

## Deliver

1. `ClipOptionsPanel` replaces the current ad-hoc panel content when exactly one clip is
   selected. Each row is 48 dp tall, its label at 11 sp in `#D2D2D3` on the left, its control
   filling the rest, separated by a 1 dp `#2E3036` divider.
2. Every control dispatches an `EditorEvent` that the ViewModel already handles where one exists;
   add events for ones that do not. Each is one undo step.
3. When nothing is selected the panel shows the project-level rows instead — a note stating that
   it acts on the whole project, and the aspect ratio chips.
4. Tests:
   - the eleven labels appear in the order above
   - changing Speed to 2× emits exactly one event and the clip's speed becomes 2.0
   - the Crop chip row sets the ratio and the preview's aspect follows
   - a disabled row reports its reason rather than doing nothing
   - a control change is a single undo entry

## Gate

Commit:

```
feat(editor): the reference's clip options — trim, speed, volume, crop, rotate, colour, filters
```

Body: the eleven labels with their reference string names, and which four are disabled and why.
