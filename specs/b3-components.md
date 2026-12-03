Build the reference's component shapes and sizes, and route the app's chrome through them.

`core/ui/.../theme/KineMasterColors.kt` now holds the reference's own colours, generated from
`res/values/colors.xml` by `tools/gen_theme.py`. `KineMasterShapes` and `KineMasterType` in the
same file hold the radii and sizes read from the selector drawables and styles. Read that file
first; it is the palette.

**Do not run Gradle.** Do not edit `KineMasterColors.kt` by hand — if a value is wrong, fix
`tools/gen_theme.py` and regenerate.

## The reference's component shapes, measured

| component | shape | source |
|---|---|---|
| buttons | **pill, 100 dp radius** | `selector_button_labeltype_singleline_*` |
| text field | **14 dp radius**, 2 dp white stroke when focused | `selector_border_editbox` |
| timeline item | 4 dp radius | `timeline3_itemCornerRadius` |
| tab label | 15 sp, `#D2D2D3`, not uppercase | `KMTabLayout` |
| primary button | 17 sp label, `#FF5B5B` fill | `KM6RedEnableButton` |
| secondary button | 17 sp label, `#43454A` fill | `KM6GrayEnableButton` |
| light button | white fill, red text | `KM6WhiteEnableButton` |
| toolbar | 44 dp tall, 12 dp top margin | `KM6CreateFragmentToolBar` |

Disabled state for every button is `#2E3036` with no border; pressed is one step darker than the
resting colour. That comes from the same three selector files and applies to all three variants.

## Deliver

### 1. `OrbiterButton`

One composable with three variants (`Primary` red, `Secondary` gray, `Light` white), a pill
shape, 17 sp label, disabled handling, optional leading icon, and a loading state that swaps the
label for a 16 dp indicator. Height 48 dp, horizontal padding 24 dp.

### 2. `OrbiterTextField`

14 dp radius, 2 dp stroke, no floating label (the reference disables it —
`hintAnimationEnabled=false`), text at 15 sp, hint at `#717376`, cursor in `#FF5B5B`.

### 3. `OrbiterTabRow`

A tab row that matches `KMTabLayout`: 15 sp labels, `#D2D2D3` when selected and `#717376`
otherwise, a 2 dp bottom indicator in `#FF5B5B`, no uppercase transform, and an animated
indicator that slides over 220 ms.

### 4. `OrbiterSnackbar`

`KMSnackbar` has zero margin — it sits flush against the bottom edge, full width, 48 dp tall,
background `#2B2937`, text `#E4E5E7` at 14 sp.

### 5. `OrbiterDialog`

`KMAppDialog` is **50% of the screen width**, background `#14171C`, 12 dp radius, a title at
16 sp in `#FAFAFA`, a body at 15 sp in `#D2D2D3`, and the buttons in a row at the bottom with a
1 dp divider above them in `#2E3036`.

### 6. Route the existing chrome through these

Every place the app currently draws its own button, tab row, dialog or text field must use these
composables instead. Grep for `Button(`, `OutlinedTextField`, `TabRow(`, `AlertDialog(` and
replace. Delete the old ad-hoc styling rather than leaving two ways to draw a button.

### 7. Tests

- the three button variants have the measured fill colours and a 100 dp corner radius
- a disabled button uses `#2E3036`
- the dialog is 50% of the width
- the snackbar has zero horizontal margin
- each of the six components appears in at least one screen after the rewrite, so the routing is
  proved and not just written

## Gate

Commit:

```
feat(ui): the reference's component shapes — pills, 14 dp fields, flush snackbar
```

Body: the table above with each value and the file it came from, and the list of files whose
ad-hoc styling was replaced.

## File ownership (a parallel agent owns the browser and the editor screen this round)

Do **not** edit any file under `feature/editor/`. Another agent is rewriting the editor's media
browser in that directory at the same time and two writers there guarantees a merge nobody can
resolve. Route the components through `feature/home`, `feature/projects`/`feature/create`, and any
dialog or sheet that lives outside `feature/editor`. Where the editor needs a component, add the
component to `core/ui` and leave a `TODO(b3-editor)` comment naming the call site; the parent will
finish that wiring after the merge.
