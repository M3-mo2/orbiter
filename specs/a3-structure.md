Rebuild the editor's structure and tool tray to match the reference.

Read `docs/reference/editor-structure.md` and `docs/reference/editor-dimens.md` first.
**Do not run Gradle** — the parent builds.

## What the reference's editor is made of

From `project_editor_fragment.xml`, the editor is a stack of **separately shown panels**, not
one always-on column:

| part | include | size |
|---|---|---|
| top action bars | `project_editor_action_bars` | 46 dip tall |
| options panel | `project_editor_options_panel` | 212 dip tall (`editor_option_height`), 190 dip wide columns (`editor_option_width`) |
| main preview | `project_editor_main_preview` | background `#ff282a34` |
| timeline | `project_editor_timeline` | |
| floating preview | `project_editor_floating_preview` | |
| asset browser | `project_editor_browser` | |
| full preview | `project_editor_full_preview` | |

The options panel is `pedit_background_color` and holds the tools in **190 dip wide columns**,
with a 212 dip height. That is the shape of the reference's tool area: a wide, short tray of
columnar panels, not a row of small icons.

## The tool menu is the reference's, not ours

The reference's own menu strings, from `values/strings.xml`:

```
default_menu_mediabrowser = "Media Browser"
default_menu_layer       = "Layer"
default_menu_audio       = "Audio"
default_menu_voice       = "REC"
default_menu_camcorder   = "Camcorder"
default_menu_camera      = "Camera"
```

Plus, from the editor's own vocabulary in the same file: `Effect`, `Blur`, `Mosaic`,
`Transition`, `Speed`, `Crop`, `Split`, `Trim`, `Mix`, `Reverse`.

Our current tray reads: Media, Layer, Text, Audio, Effects, Transition, Speed, Volume, Crop.
**That is the wrong menu.** Replace it with the reference's primary row:

```
Media Browser | Layer | Audio | REC | Camcorder | Camera
```

and make each open the correct panel. On **Media Browser**, the reference shows its own media
categories (`amediabrowser_category_*`): Albums, Artists, Music, Folders, Recorded, SFX,
Songs, Genres, Short Music, Theme Music. Use that list as the browser's tabs.

## Deliver

### 1. The structure

`feature/editor` — a `Box` with, in z-order:

- the preview area (16:9, background `#282A34`)
- below it the **options panel row**: 212 dp tall, scrollable horizontally in 190 dp columns
- the timeline
- the tool row itself as 46 dp of action bar above the timeline

When a tool is open the panel shows its options; when nothing is open the panel is hidden and
the timeline grows. That behaviour is what makes the reference feel like an editor rather than
a form.

### 2. The tool row

Six items with the reference's labels, each an icon above an 11 sp label, laid out across the
width. Tapping Media Browser or Layer opens a browser sheet; REC starts a recording flow (which
may be a stub that says it needs microphone permission); Camera and Camcorder may be stubs that
explain they need a camera — but the **labels and positions must be the reference's**.

The effects, transitions, speed, crop and volume actions move **into** the options panel for the
selected clip, which is where the reference puts them.

### 3. Motion

The reference slides the options panel up over 350 ms with a decelerate curve and fades the
timeline down beneath it. Reuse `EditorMotion`.

### 4. Tests

- the tool row exposes exactly those six labels in that order
- opening Media Browser shows the ten category tabs
- with a clip selected, the options panel shows Effect, Transition, Speed, Crop and Mix
- closing the panel returns the timeline to full height

## Gate

Commit:

```
feat(editor): the reference's panel structure and tool menu
```

Body: what the tray was, what it is now, and which reference strings each label comes from.
