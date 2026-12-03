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
| media browser | a plain file picker | categories + 120×70 grid + multi-select | **written in b2 — 1472 lines, building** |
| component shapes | ad-hoc per screen | pills (100 dp), 14 dp fields, 50% dialogs, flush snackbar | **written in b3 — six components, routing in progress** |
| home screen | ad-hoc | 132×102 cards, four tabs, an 88 dp guide block | **spec ready — b4** |
| clip options | partial | eleven labelled rows, seven functional | **spec ready — b5** |

## Next, in order

1. **b4** — the home screen: `HomeScreenActivity`'s own layouts give four tabs (Home, Search,
   Create, Me), a 44 dp "My Projects" title with "See All", a horizontal row of 132×102 cards, and
   an 88 dp guide block reading "Tap the Create New button to start editing!". The create dialog's
   six rows come from `fragment_create_project.xml`.
2. **b5** — the clip options panel: Trim/Split, Speed (0.25×–4× with Reverse), Volume (0–200%),
   Crop, Rotate/Mirroring, Color, Filter, then Opacity, Fade, Layer, Animation. The last four are
   disabled with a stated reason rather than silently inert.
3. Then the remaining reachable screens. The reference ships 76 layouts against our 9 screens;
   establish the path to a screen from the editor's tools before writing it. A screen nobody can
   open is not parity.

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
