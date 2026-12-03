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
| action bar | 52 dp horizontal across the top | **46 dp vertical strip on the left** | fixed in `feat/geometry` |
| options panel | always a bottom sheet | 212 dp below preview (portrait) / 190 dp right (landscape) | fixed in `feat/geometry` |
| timeline row | 82 dp | **36 dp** | fixed in `feat/geometry` |
| duration strip | between preview and timeline | inside the preview container | fixed in `feat/geometry` |
| duration strip colour | `#1E1D28` | `#1D1C26` | fixed in `feat/geometry` |
| media browser | a plain file picker | categories + 120×70 grid + multi-select | **spec ready — b2** |
| component shapes | ad-hoc per screen | pills (100 dp), 14 dp fields, 50% dialogs, flush snackbar | **spec ready — b3** |

## Next, in order

1. **b2** — the media browser: ten categories at 50 dp, a 120×70 grid at 4 dp spacing, 16 dp
   overlay icons, multi-select, the reference's empty message.
2. **b3** — the six components to their measured shapes, and route every screen through them so
   there is one way to draw a button.
3. Then the remaining screens the reference has and we do not. The reference ships 76 layouts;
   we have 9 screens. Establish which of the remaining ones are reachable from the editor's tools
   before writing any: a screen nobody can open is not parity.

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
