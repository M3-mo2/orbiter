Fix the editor's geometry against the reference's constraint graph, and fix the timeline's row
density.

Read `docs/reference/editor-geometry.md` first — it is generated from both
`layout/project_editor_fragment.xml` and `layout-land/project_editor_fragment.xml`. It is the
spec; do not re-derive it.

**Do not run Gradle.** The parent builds. Do not inspect dependency jars. Write, commit, finish.

## What is wrong today, measured

A screenshot of the running app was rendered and its pixels measured at xhdpi (2 px per dp):

| region | we have | reference |
|---|---|---|
| top bar | 52 dp, **horizontal across the top** | **46 dp, vertical strip on the left** |
| options panel | always a bottom sheet | 212 dp tall below the preview in portrait, **190 dp wide on the right** in landscape |
| timeline rows | **82 dp** | **36 dp** |
| timeline band background | `#1A1A26` | `#252730` even / `#1E212A` odd |
| duration strip | between preview and timeline | **inside** the preview area |
| duration strip colour | `#1E1D28` | `#1D1C26` |

## The target

### Portrait

```
Row {
  ActionBarStrip(width = 46.dp, fillMaxHeight)
  Column {
    Preview(weight 1)
    OptionsPanel(height = 212.dp, insets 4.dp)
    Timeline(weight 1, min 240.dp)
  }
}
```

### Landscape

```
Row {
  ActionBarStrip(width = 46.dp, fillMaxHeight)
  Column {
    Row {
      Preview(weight 1)
      OptionsPanel(width = 190.dp, start inset 4.dp)
    }
    Timeline(weight 1, min 240.dp)
  }
}
```

`LocalConfiguration.current.orientation` decides; both branches must exist and both must be
reachable without restarting the screen.

### The action bar strip

A vertical column, 46 dp wide, full height, background `km_slate_medium` = `#383E49`, holding
the reference's tools stacked: **Media Browser, Layer, Audio, REC, Camcorder, Camera**, each a
48 dp tall touch target with a 24 dp icon and an 8 sp label, separated by a 1 dp divider
(`divider_h01dp_bg_km_navy`). A tool that is open shows its icon in the accent colour.

The project actions — back, name, undo, redo, export — move to the **top of that strip**, above
the tools, because the reference has no horizontal title bar in the editor at all.

### The options panel

Keep the existing `EditorOptionsPanel` content, but it must be laid out as a scrolling row of
190 dp columns in landscape and a scrolling row of columns across a 212 dp tall band in
portrait. One composable, two placements.

The 350 ms slide-up animation is for portrait only; in landscape the panel **is** there and
changes width, so animate the width over 200 ms instead.

### The preview

`#282A34` container, the video letterboxed inside it, and the **duration strip inside the
container** at its bottom edge — not between the preview and the timeline. The expand control,
the filter slider and the shutter stay where they are relative to the preview.

### The timeline

- **rows are 36 dp, exactly** — if a row measures more, something is padding it; find it
- row backgrounds alternate `#252730` / `#1E212A` with no gaps
- the band's own background is `#1F212A`
- the duration strip inside the preview is `#1D1C26`

## Deliver

1. `EditorScreen` split into `EditorPortrait` and `EditorLandscape`, chosen by orientation.
2. `ActionBarStrip` as its own composable.
3. `TimelineTokens` gains `actionBarWidth = 46.dp`, `optionWidth = 190.dp`,
   `optionHeightPortrait = 212.dp`, `spinnerBg = Color(0xFF1D1C26)`,
   `actionBarBg = Color(0xFF383E49)`.
4. A test that asserts each of those token values against the reference numbers, and a test
   that the portrait tree puts the panel below the preview while the landscape tree puts it to
   the right. Use `onNodeWithTag` positions if convenient, or assert on a pure layout-decision
   function `fun panelPlacement(orientation: Int): PanelPlacement` — the pure function is
   easier to test and is what I want if positions are awkward.

## Gate

Commit:

```
fix(editor): place the panels where the reference places them, and make rows 36 dp
```

Body: the six measured values before and after, and which reference file each placement comes
from.
