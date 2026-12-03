Build the create-project screen the reference actually has.

Today tapping "new project" invents a project with no questions asked. The reference asks.
`docs/reference/create-project.md` holds its view tree; follow it exactly.

**Do not run Gradle.** The parent builds.

## The reference's screen

From `fragment_create_project.xml`:

- 56 dp toolbar, background `km5_dg6`
- **name**: label then a 44 dp `EditText` with a `search_field_selector` background
- **aspect ratio**: seven radio buttons — `16:9`, `9:16`, `1:1`, `4:3`, `3:4`, `4:5`, `2.35:1`
  — each with `selector_aspect_ratio_background`
- **advanced** (collapsed behind a group):
  - **crop mode**: fit / fill / random (`new_project_crop_fit|fill|random`)
  - **photo duration**: label, value, slider — how long a still image lasts
  - **transition duration**: label, value, slider — the default transition length
- a 50 dp primary button at the bottom: `button_create_new_project`

## Deliver

### 1. Model

`Project` needs `defaultPhotoDurationMs` and `defaultTransitionMs` alongside the existing
`aspectRatio`. Room migration, exported schema, no destructive fallback.

Add `ImageFit { FIT, FILL, RANDOM }` to the model and store it on the project.

### 2. The screen

`feature/home` (or a new `feature:newproject`) — a full screen, not a dialog:

- toolbar with a close button and the title
- name field, prefilled `Untitled` and already focused
- the seven aspect-ratio chips in one wrapping row; the selected one is filled with
  `OrbiterPalette.Accent`
- a preview rectangle that changes shape with the ratio as you tap — the reference shows the
  frame, and it is the reason the chips are understandable
- an **Advanced** expander holding crop mode and the two sliders
- the create button pinned at the bottom, full width, 50 dp

**Create** writes the project with those values and navigates straight into the editor, the way
the reference does. It must not open an empty project — it should offer to add media, and the
media picker should open on the first frame.

### 3. Strings

Use the reference's own labels where they exist: `Length`, `Advanced`, `16:9`, `9:16`, `1:1`,
`4:3`, `3:4`, `4:5`, `2.35:1`. Write our own for crop mode and the durations, in the same voice
(short, sentence case, no exclamation marks).

### 4. Tests

- the seven ratios are present and exactly one is selected
- creating with a name and a ratio persists both
- the advanced section is collapsed by default and expands
- a blank name falls back to a generated one rather than an empty title

## Gate

Commit:

```
feat(project): the reference's create-project screen
```

Body: which values are new on the model, and which reference resource each control mirrors.
