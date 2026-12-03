# ORBITER — what is done, what is measured, what is next

A plan that survives a context reset. Numbers here are read out of the reference or measured from
a render; opinions are marked as such. Keep this file current: it is the only durable record of
intent.

## The reference

KineMaster 6.0.3, decompiled with REA at `/home/zerops/rea/work`. The **code is obfuscated**
(`La/a;`, 110 single-letter packages, zero readable `com/kinemaster` classes), so it is not a
source of code. The **resources are complete and legible** — 476 colours, 987 styles (35 of them
the app's own), 76 layouts, 57 animation files, 980 drawables — and they are the only reference
used for geometry, colour, type and copy.

## Tooling built for this

| tool | what it answers |
|---|---|
| `tools/gen_theme.py` | generates `KineMasterColors.kt` from the APK's `colors.xml`, resolving `@color` aliases and reporting anything the reference does not define |
| `tools/measure_editor.py` | measures a rendered screenshot against the reference dp/hex values and prints OK / not found per measure |
| `ScreenshotTest` | renders a screen to PNG in Robolectric with real Skia — no emulator needed |

The screenshot route matters: there is no `/dev/kvm` and no binder on the build host, so no
emulator and no Redroid. `View.draw(Canvas)` on a composed `ComposeView` is the only way to see
the UI, and it works.

## Done

Milestones M1–M7 built and merged: skeleton, Room model and dashboard, the editor screen, drag
and rotation, the timeline on one drawing surface, playback via a clipped `MediaItem` playlist,
effects (5 blur, 3 mosaic, 25 blend modes, 4 transitions), audio (gain, fades, waveforms),
export (`Transformer`), plus the layer menu with text, sticker, handwriting and image.

Reference parity passes merged: home screen and timeline, the layer menu, the exporter, the
generated palette.

## Measured gaps still open

| what | we had | reference | status |
|---|---|---|---|
| action bar | 52 dp horizontal across the top | **46 dp vertical strip on the left** | fixed, measured 46.0 dp |
| options panel | always a bottom sheet | 212 dp below preview (portrait) / 190 dp right (landscape) | fixed, measured 212.0 dp in portrait |
| timeline row | 82 dp | **36 dp** | fixed, measured 36.0 dp |
| duration strip | between preview and timeline | inside the preview container | fixed |
| duration strip colour | `#1E1D28` | `#1D1C26` | fixed |
| media browser | a plain file picker | categories + 120×70 grid + multi-select | **merged — 120×70 grid, 10 categories, 46 tests** |
| component shapes | ad-hoc per screen | pills (100 dp), 14 dp fields, 50% dialogs, flush snackbar | **merged — six components, 18 tests** |
| home screen | ad-hoc | 132×102 cards, four tabs, an 88 dp guide block | **merged — OrbiterApp with four tabs, 132×102 cards** |
| clip options | partial | eleven labelled rows, seven functional | **merged — eleven rows, seven functional, 55 editor tests** |

## Where the work stands

111 tests across seven modules, zero failures. `v0.8.1` publishes an APK from GitHub Actions on
a tag, with its digest, so a build is a URL rather than a local file.

## Fixed since the plan above was written

- **Video lanes.** Every clip with `trackIndex <= 0` was mapped into a single track, so a second
  video layer could not exist. Clips are now assigned to lanes by interval partitioning — first
  lane whose last clip ends at or before this one starts, a new lane otherwise, touching clips
  sharing a lane — and each lane becomes its own row. A vertical drag moves a clip between lanes
  and is refused when the target is occupied rather than silently overlapping. This is the defect
  the owner named in the first message, and it was found by reading the mapper, not by guessing.

## What the reference does not have

- **No text editor screen.** Searching every layout for text-layer surfaces returns only the
  options panel and the timeline item. A text layer is edited in place on the preview; the panel
  offers colour, size, font and "Apply to All". Building a modal text editor would be a different
  app, so do not.
- **No top bar in the editor.** The action bars are a 46 dip vertical strip; the project actions
  live at the top of that strip.

## Next, in order

1. **b8 — the layer popup.** `layer_selection_popup.xml` is 160 × 196 dip with a 104 dip text
   column and five rows at 24/28/32/28/24 dip: Media, Effect, Sticker, Text, Handwriting. In flight.
2. **The remaining reachable screens.** The reference ships 76 layouts against our 9 screens.
   Establish the path to a screen from the editor's tools before writing it. A screen nobody can
   open is not parity.
2. **The four disabled clip options** — Opacity, Fade, Layer, Animation. They exist and say why
   they are inert; each needs its engine path before it can be enabled.
3. **The text, sticker and handwriting editors.** The layer menu inserts layers, but editing an
   existing one is not wired.
4. **The reference's transition picker.** Crossfade and Fade to Black are real; the other
   transitions in the reference are not.

## What this project has learned to measure, and how

Three tools, and every claim in this file came from one of them:

- `tools/gen_theme.py` — the palette, generated from `colors.xml`, never hand-written.
- `tools/measure_editor.py` — a screenshot against reference dp and hex, printing OK / not found.
- `ScreenshotTest` — a real Skia render of any screen, in both orientations, with no emulator.

The method that produced the fixes: render, measure, compare to the reference value, fix, render
again. Six disagreements settled in minutes after hours of arguing from memory — and the two
that memory could never have found (the panel arrives from the right, and
`fragment_fast_out_extra_slow_in` is a pathData rather than a bezier) came out of reading the
animation resources beside the layouts.

## Rules that have cost time

- **Never push a merge before the merged tree has built.** A push that has not built is a
  failure delivered to the user as a success.
- **Kotlin compiles in-process** (`kotlin.compiler.execution.strategy=in-process`). The Kotlin
  daemon cannot start reliably on a 4.6 GB container.
- **Read `layout-land/` as well as `layout/`.** The editor's two orientations differ in the
  action bar's axis and the panel's placement; reading only the portrait file produced a layout
  that was wrong in both.
- **A subagent that says it finished may have only written files.** Verify with a build and with
  `git log`, not with the transcript.
- **Do not hand-edit generated files.** `KineMasterColors.kt` says so in its own header.
