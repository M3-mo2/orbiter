# The surface language, measured

Every shape in the reference is a **stack of layers**, not a flat fill. This is the thing that
made our UI look like a wireframe even after the icons arrived: an icon on a flat rectangle still
looks like an icon on a rectangle.

Read out of the shipped drawables in `res/drawable/`. The insets are why a reference button looks
like it has depth at 30dp tall.

## Rectangle button — `bt_surface_rectangle_{enabled,pressed,selected,disabled}.xml`

Declared **68 × 36 dip**, viewport 68 × 36.

| layer | inset from edge | fill | note |
|---|---|---|---|
| 1 outer rim | 0 to 0.5dp | `#15191D` | the dark 0.5dp edge |
| 2 body | 2dp | `#2E2C3C` enabled · `#24222F` pressed | the fill |
| 3 inner hairline | 2.5dp, 1dp stroke | `#FFFFFF` @ **2%** alpha | the "gloss" that reads as bevel |

Selected is **identical to enabled** in the asset — selection in the reference is shown by the icon
colour (`km_red`), not by the surface.

## Circle button — `bt_surface_circle_{...}.xml`

Declared **34 × 34 dip**, radius 17.

| layer | radius | fill |
|---|---|---|
| 1 outer | 17dp | `#121319` |
| 2 body | 14dp | `#2E2B3C` enabled · `#24222F` pressed |
| 3 hairline | 13.5dp, 1dp stroke | `#FFFFFF` @ 2% |

## Primary (red) button — `rect_gradient_red_round_enabled.xml`

```
gradient  startColor #F8C17E  →  endColor #FF5B5B  angle 0 (left to right)
corners   radius 10dp
```

**It is a gradient, not a flat red.** Ours is flat `#FF5B5B`. That single difference is most of why
the export button does not read as the reference's.

## Text field — `selector_border_editbox.xml`

```
stroke   2dp
normal   #A1A1A2   (km_5_dg_3_w_10_w_30)
focused  #FFFFFF
disabled #A1A1A2
fill     transparent
radius   14dp
```

## Timeline

```
track bg   timeline_track_bg.xml -> flat #252730 (even) / #1E212A (odd)
```

The track surface is flat. The depth there comes from the *clip* drawables and the grips, which are
nine-patches and are used as-is.

---

# The work, split

Seven units. Each ships alone, gets its own screenshot, and leaves the app buildable.

## W1 — surfaces

`KineSurface` in `core:ui`: rim + body + inner hairline, for rectangle and circle, with
enabled/pressed/selected/disabled. Swap `OrbiterButton` onto it, gradient primary.
**Screens:** every button in the app changes at once.

## W2 — timeline visual language

Clip body from the reference's own drawables, grip nine-patches at the ends, the `#664A90E2`
transition band with its 1dp border, the time header from `header_currenttime_default.9`,
the playhead niddle from `niddle_header_currenttime_default.9`.

## W3 — panel chrome

The options panel and layer popup backgrounds from `popup_bg_no_arrow.9` + `popup_shadow.9`,
row separators at the reference's 1dp, section headers.

## W4 — effect tiles

`img_transition_bg` / `_selected` / `_set` as the tile backing, `btn_add_transition` as the add
affordance, `fx_folder` for folders, the selected ring from `img_transition_bg_selected`.

## W5 — selector states

Every tappable thing gets the reference's four states. Currently most of our controls have none:
pressing does nothing visible until the state change lands.

## W6 — typography and metrics

Tool labels at the reference's size, the `km_light_cool_gray #E3E4E5` icon tint, the disabled
`#575C65`, names in the rail truncating the way the reference truncates them.

## W7 — parity sweep

One screenshot per screen, measured against the reference's dimens, and a list of what still
differs — with the pixel numbers, not an opinion.
