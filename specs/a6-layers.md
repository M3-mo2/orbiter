Build the **Layer menu** — the panel behind the Layer button — with the reference's own items.

The reference's Layer menu, from its `layer_menu_*` strings:

```
Media | Video | Image | Text | Sticker | Handwriting | Effect | Group
```

and each item's panel follows the same shape: a list of categories on the left, a preview of
the result on the right.

**Do not run Gradle.** The parent builds.

## Deliver

### 1. `feature:editor` — `LayerSheet`

A bottom sheet, `editor_option_height` 212 dp tall, opening from the Layer button. Eight items
across, icon above an 11 sp label, horizontally scrollable if it overflows. Tapping one opens
that layer's sub-panel; the sheet stays, the sub-panel replaces the content.

### 2. The sub-panels — at least these four, working

- **Text** — a text field, a colour row, and a size slider. Adding it creates a `Layer` of kind
  `TEXT` at the playhead, lasting `project.defaultLayerDurationMs` (add that field with a
  3 s default; the reference calls it *Default Duration of a Layer*). The layer appears in its
  own timeline row immediately.
- **Sticker** — a grid of built-in shapes drawn with Compose (circle, square, star, arrow,
  heart, speech bubble). Choosing one creates a `STICKER` layer at the playhead.
- **Handwriting** — a canvas the user draws on with a finger, a colour and a width; on
  *Done* it rasterises to a bitmap and creates a `HANDWRITING` layer.
- **Image** — opens the photo picker and creates an `IMAGE` layer.

**Video**, **Media**, **Effect** and **Group** may open a stub that says the item is coming —
but the labels and the layout must be the reference's.

### 3. Layers are real

Today `Layer` exists in the model but nothing creates one from the UI. Every one of the four
panels above must insert through a new `AddLayer` use case, appear on the timeline in its own
row at the correct position, and be undoable as one step.

A layer's duration is editable by dragging its clip's edges, exactly like a media clip — the
timeline already supports that once the block is `editable = true`.

### 4. Selecting a layer selects the clip

Tapping a layer's block selects it and shows the options panel for a layer: Duration, and for
text its content and colour. Keep it simple: duration plus delete.

### 5. Tests

- the sheet lists exactly the eight labels in order
- adding a text layer inserts one row and one block at the playhead
- adding a sticker layer picks the right kind
- a layer block's trim cannot go below 200 ms
- undo removes the layer

## Gate

Commit:

```
feat(layer): the reference's layer menu, with text, sticker, handwriting and image
```

Body: which of the eight items work, which are stubs, and where the default layer duration is
stored.
