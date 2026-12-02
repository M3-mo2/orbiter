# ORBITER

A clean-room Android video editor that follows the product surface documented in
`docs/analysis/` without using code or assets from the analysed application.

## Milestone status

| Milestone | Status | Notes |
|---|---|---|
| M1 — buildable skeleton | Verified | Multi-module Gradle build, Compose theme, Hilt, Room and Media3 wired. |
| M2 — project model and persistence | Verified (build/tests) | Immutable model, Room schema with exported schema, repository round-trip tests, dashboard with create/rename/delete. |
| M3 — the editor screen | Implemented, awaiting CI | MVI editor with preview, transport, multi-track timeline (scroll, pinch zoom, trim handles, snapping), tool tray and photo picker. Device rendering UNVERIFIED. |
| M4 — playback and trimming | Implemented, awaiting CI | Media3 composition playback, seeking/scrubbing, real source durations, 200 ms trim floor and split-at-playhead. Device playback UNVERIFIED. |

## What works in M3

- `:feature:editor` now owns the real editor screen. State is `EditorUiState` and every
  intent is an `EditorEvent`, handled by `EditorViewModel`; the composables only receive
  immutable state plus callbacks.
- **Top bar** — back, an inline editable project name, undo/redo (clip-level history) and
  an Export button (export pipeline lands in M7).
- **Preview surface** — a 16:9 black frame placeholder with a centred play/pause control.
- **Transport row** — `mm:ss.SS` playhead / total time, skip-to-start, play/pause,
  contextual delete for the selected clip, and a fullscreen toggle.
- **Timeline** — stacked video/audio/layer tracks built to the measured reference
  geometry in `:core:ui` (`TimelineTokens`): 36dp rows with no gutters and alternating
  `rowEven`/`rowOdd` backgrounds, 4dp rounded clip blocks with a 2dp inset selection
  border, and a colour per clip kind (video is `rowEven` lightened 8%, text yellow,
  sticker red, handwriting orange, effect blue, audio teal/violet/grey). Horizontal pan
  and pinch zoom (20–400 px/s), 9dp trim handles with 20dp hit areas, drag-to-move for the
  selected clip (horizontal changes its start, vertical retargets a track, with overlap
  snapping), a 20dp time ruler with per-second ticks and 9sp labels every five seconds, an
  18dp playhead container whose accent line runs through the rows, snap-to-edge within
  8dp, and a 60dp auto-scroll margin while dragging.
- **Rotation** — the editor resets its orientation to sensor landscape only while the
  editor destination is on screen; the dashboard keeps following the device. Editor
  viewport state (playhead, selection, zoom) is also kept in `SavedStateHandle`.
- **Tool tray** — Media, Layer, Text, Audio, Effects, Transition, Speed, Volume and Crop,
  each wired to a callback. Media opens the system photo picker and inserts the chosen
  clip at the playhead; the timeline scrolls the new clip into view.
- Deleting a selected clip ripples the later clips on its track left, closing the gap.
- `:core:domain` gained a tested `DeleteClip` use case. `:core:data` is unchanged.

## What works in M4

- `:core:media` gained `TimelineCompositionFactory`, which turns the timeline clips into a
  Media3 `Composition` with the source trims applied and a native `addGap` black segment
  for holes between clips. A source that cannot be opened is skipped and reported instead
  of failing the whole composition.
- `MediaDurationReader` uses `MediaMetadataRetriever` before a picked clip is inserted, so
  a clip starts with its real duration instead of a placeholder.
- The editor preview is a real `CompositionPlayer` surface, created once per screen and
  released on dispose. Play/pause drives the player; a frame tick while playing feeds the
  player position back into the playhead. Seeking and ruler scrubbing seek the player, and
  scrubbing pauses first, resuming on release when it was playing.
- The transport total is the composition duration. Trim edges enforce a 200 ms minimum
  range, split at the playhead partitions the source trim exactly, and unreadable clips
  are surfaced in a snackbar.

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
- `TimelineTokensTest`: every timeline dp/sp value and colour equals the measured
  reference table in `docs/analysis/timeline.md`.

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
- **M4 playback** — no emulator is available here, so composing and playing the Media3
  sequence, the visible video surface, seeking/scrubbing and audio output are **UNVERIFIED**.
  The code is wired to the Media3 1.5.1 `CompositionPlayer` and reads correctly, but the
  preview was not observed on a device.
