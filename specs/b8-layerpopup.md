Make the layer menu a popup with the reference's measured shape, and let a layer be edited
where it sits.

**Do not run Gradle.** Do not open `strings.xml` or `public.xml` — 230 KB and 925 KB; every value
you need is below. If you think one is missing, `grep -o '<string name="X">[^<]*' <file>` for that
single name.

Own `feature/editor/LayerSheet.kt` and new files beside it. Do not touch
`EditorContract.kt`, `EditorViewModel.kt` or `TimelineCanvas.kt` — a parallel run is editing those.

## What the reference actually does

`res/layout/layer_selection_popup.xml` is **not a screen**. It is a small anchored popup beside the
Layer button, 160 × 196 dip, holding a text column 104 dip wide with five rows in this order and
these heights:

| row | string | height |
|---|---|---|
| Media | `layer_menu_media` — "Media" | **24 dip** |
| Effect | `layer_menu_effect` — "Effect" | **28 dip** |
| Sticker | `layer_menu_sticker` — "Sticker" | **32 dip** |
| Text | `layer_menu_text` — "Text" | **28 dip** |
| Handwriting | `layer_menu_handwriting` — "Handwriting" | **24 dip** |

The popup has a masking-angle background (`layer_selection_popup_mask`, full height) whose width
is a dimension of its own — so it is a shaped panel, not a rounded rectangle. Rows are separated
by a 1 dip vertical `View`.

The reference's sticker guidance, shown when a sticker is placed, is exactly:

```
sticker_guide1 = 1. Drag to move
sticker_guide2 = 2. Pinch to change size(or rotate)
sticker_guide3 = 3. Tap to paste
```

And its text-layer settings include `text_apply_to_all` = **"Apply to All"**, which applies the
current text styling to every text layer, with the confirmation `text_apply_to_all_applied` =
**"Applied to all text layers."**

**There is no separate text editor screen in the reference.** A text layer is edited in place:
typing goes to the layer on the preview, and the options panel holds colour, size, font and
"Apply to All". Do not build a modal text editor; that would be a different app.

## Deliver

### 1. `LayerMenuPopup`

A popup anchored to the Layer tool, 160 × 196 dip, 104 dip text column, the five rows above in
that order at those heights, 1 dip separators, the reference titles verbatim. Selecting a row
starts that kind of layer; the popup closes. It replaces whatever the Layer tool opens today.

Media, Effect and Sticker are present because the reference has them; if their flow is not built,
selecting one shows a one-line message naming what is not ready rather than doing nothing.

### 2. Sticker guidance

When a sticker layer is created and has not been moved yet, show the three reference lines, in
order, verbatim, in the options panel. They disappear after the first drag.

### 3. Editing a text layer in place

Selecting a text layer shows its text in an editable field **inside the options panel** — not a
modal, not a new screen. Editing it updates the layer live on the preview. The field is 44 dip
tall with the 14 dip radius the reference uses for text inputs.

Add **"Apply to All"** below it, which sets every text layer's colour, size and font to the
selected layer's values in one undo step, then shows **"Applied to all text layers."**

### 4. Tests

- the popup is 160 × 196 dip and its column 104 dip
- the five rows appear in the order above with the reference titles verbatim
- their heights are 24, 28, 32, 28, 24 dip
- selecting Text creates a text layer and closes the popup
- selecting Effect, which has no flow yet, reports that rather than doing nothing silently
- the three sticker guide lines appear in order and disappear after a drag
- editing the text field changes the layer's text in the state
- Apply to All changes every text layer and is a single undo entry
- the confirmation string is exactly "Applied to all text layers."

## Gate

Commit:

```
feat(layer): the reference's layer popup, and text edited in place
```

Body: the measured table, the three sticker lines, and the sentence that the reference has no
separate text editor screen.
