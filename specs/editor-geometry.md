# The editor's real constraint graph, and why our layout is wrong

Read out of the reference's `project_editor_fragment.xml` in **both** `layout/` and
`layout-land/`. The constraint attributes are the facts; this note states them and then states
what our editor does instead.

## Portrait

| part | width | height | constraints |
|---|---|---|---|
| action bars | **46 dip** | fills | left edge, top to bottom |
| main preview | fills | fills | `Top_toTopOf(parent)`, `Bottom_toTopOf(options_panel)`, `Start_toEndOf(action_bars)` |
| options panel | fills | **212 dip** | `Top_toBottomOf(main_preview)`, `Start_toEndOf(action_bars)`, `marginTop=4`, `marginStart=4` |
| timeline | fills | fills | `Top_toTopOf(timeline_action_bars)`, `Start_toEndOf(timeline_action_bars)`, `Bottom_toBottomOf(parent)` |

So portrait is:

```
┌──────┬───────────────────────────┐
│ 46dp │  preview                  │
│      ├───────────────────────────┤
│ vert │  options panel            │
│ ical │  212 dip, 4 dip insets    │
│ strip├───────────────────────────┤
│      │  timeline                 │
└──────┴───────────────────────────┘
```

## Landscape

| part | width | height | constraints |
|---|---|---|---|
| action bars | **46 dip** | fills | left edge, top to bottom |
| main preview | fills | fills | `End_toStartOf(options_panel)`, `Bottom_toTopOf(timeline)` |
| options panel | **190 dip** | fills | `Start_toEndOf(main_preview)`, `End_toEndOf(parent)`, `Top_toTopOf(parent)`, `Bottom_toBottomOf(action_bars)` |
| timeline | fills | fills | full width along the bottom |

So landscape is:

```
┌──────┬─────────────────┬──────────┐
│ 46dp │  preview        │ options  │
│      ├─────────────────┤ 190 dip  │
│ vert │  timeline       │ full     │
│ ical │                 │ height   │
└──────┴─────────────────┴──────────┘
```

## What this means

1. **The action bars are a vertical strip on the left, 46 dip wide, full height** — not a
   horizontal bar across the top. Ours is a horizontal top bar.
2. **The options panel changes axis with the orientation**: 212 dip tall and full width in
   portrait; 190 dip wide and full height on the **right** in landscape. Ours is always a
   bottom sheet.
3. **The timeline keeps the full width at the bottom in both**, and the preview shrinks rather
   than the timeline.
4. The panel has **4 dip insets** (`marginTop` in portrait, `marginStart` in both) and is filled
   with `pedit_background_color`.

Everything else about the editor — the duration strip, the expand control, the shutter — sits
*inside* the preview rectangle, which is why the preview is the part that gives way.

## Consequences for our code

Our `EditorScreen` composes a `Column` with a top bar, the preview, a duration strip, the
timeline and a bottom tool row. Every one of those placements is wrong against the graph above:

- the tool row must move from the bottom to a 46 dip left strip
- the options panel must become orientation-aware: below in portrait, right in landscape
- the duration strip belongs inside the preview area, not between it and the timeline
