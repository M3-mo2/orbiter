# ORBITER

A clean-room Android video editor that follows the product surface documented in
`docs/analysis/` without using code or assets from the analysed application.

## Milestone status

| Milestone | Status | Notes |
|---|---|---|
| M1 — buildable skeleton | Verified | Multi-module Gradle build, Compose theme, Hilt, Room and Media3 wired. |
| M2 — project model and persistence | Verified (build/tests) | Immutable model, Room schema with exported schema, repository round-trip tests, dashboard with create/rename/delete. |
| M3 — the editor screen | Implemented, awaiting CI | MVI editor with preview, transport, multi-track timeline (scroll, pinch zoom, trim handles, snapping), tool tray and photo picker. Device rendering UNVERIFIED. |

## What works in M3

- `:feature:editor` now owns the real editor screen. State is `EditorUiState` and every
  intent is an `EditorEvent`, handled by `EditorViewModel`; the composables only receive
  immutable state plus callbacks.
- **Top bar** — back, an inline editable project name, undo/redo (clip-level history) and
  an Export button (export pipeline lands in M7).
- **Preview surface** — a 16:9 black frame placeholder with a centred play/pause control.
- **Transport row** — `mm:ss.SS` playhead / total time, skip-to-start, play/pause,
  contextual delete for the selected clip, and a fullscreen toggle.
- **Timeline** — stacked video/audio/text tracks, 64dp track rows with 4dp gutters,
  horizontal pan and pinch zoom (20–400 px/s), 6dp rounded clip blocks (video
  `#20292C` with a 2dp `#07A499` leading edge, audio `#6843D3`, text `#2E2C3C`),
  accent selection border with trim handles on both edges, drag-to-move for the selected
  clip (horizontal changes its start, vertical retargets a track, with overlap snapping),
  a time ruler with per-second ticks and labels every five seconds, and an accent playhead
  with a triangular head that snaps to clip edges within 8dp.
- **Rotation** — the editor resets its orientation to sensor landscape only while the
  editor destination is on screen; the dashboard keeps following the device. Editor
  viewport state (playhead, selection, zoom) is also kept in `SavedStateHandle`.
- **Tool tray** — Media, Layer, Text, Audio, Effects, Transition, Speed, Volume and Crop,
  each wired to a callback. Media opens the system photo picker and inserts the chosen
  clip at the playhead; the timeline scrolls the new clip into view.
- Deleting a selected clip ripples the later clips on its track left, closing the gap.
- `:core:domain` gained a tested `DeleteClip` use case. `:core:data` is unchanged.

### Editor layout (for a human to check without a build)

On a portrait phone the screen is, top to bottom: a 56dp dark top bar; a wide 16:9 black
preview (the largest element) with a round play button in the middle; a 48dp transport
strip; the timeline filling the remaining height with a ruler, a video track, and any
audio/text tracks below it; and a horizontally scrolling icon-and-label tool tray along
the bottom. Everything uses the dark palette from `SPEC.md` — no purple theme, no
default Material blue.

## Verification

The local gate is:

```sh
JAVA_HOME=/tmp/opencode/jdk17 ./gradlew :app:assembleDebug test
```

The supplied JDK in this environment is headless and has no `jlink`; the bundled JDK at
`/tmp/opencode/jdk17` is used for the Android build. The build and all unit tests pass:

- `ComputeTimelineGeometryTest`: empty timeline, single clip, overlapping offsets,
  speed-adjusted duration and trimmed source duration.
- `ProjectUseCasesTest`: create, rename, delete, add clip and split clip.
- `ProjectRepositoryImplTest`: Room round-trip against an in-memory database, ordering,
  updates and delete cascade.
- `ModelSurfaceTest`: the 25 documented blend modes plus the complete effect, layer and
  aspect-ratio families.

### UNVERIFIED

The dashboard and editor could not be exercised on an emulator or physical device in this
environment. The Compose screens compile and are wired into `MainActivity`, but the
following runtime behaviours are **UNVERIFIED**:

- Rendering the project grid and empty state on a device.
- Creating a project from the FAB and navigating into the editor.
- Long-press rename and delete dialogs against the on-disk Room database.
- **Editor screenshots** — no emulator is available here, so no M3 screenshots could be
  captured. The expected layout is described in the "Editor layout" section above.
- Opening the system photo picker, inserting a clip at the playhead and auto-scrolling it
  into view.
- Pinch zooming, panning, dragging trim handles, snap-to-edge, inline rename, and
  ripple deletion on a real touch screen.
- Dragging a clip horizontally/vertically, the 1.15x lift, overlap snapping, and the
  single undo entry per completed drag.
- Rotating the device on the dashboard and inside the editor, including the landscape-only
  editor orientation and `SavedStateHandle` restoration after process death.
- Compose animation/preview of the timeline at different pixel densities.
