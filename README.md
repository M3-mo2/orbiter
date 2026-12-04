# ORBITER

A clean-room Android video editor that follows the product surface documented in
`docs/analysis/` without using code or assets from the analysed application.

## Milestone status

| Milestone | Status | Notes |
|---|---|---|
| M1 — buildable skeleton | Verified | Multi-module Gradle build, Compose theme, Hilt, Room and Media3 wired. |
| M2 — project model and persistence | Verified (build/tests) | Immutable model, Room schema with exported schema and repository round-trip tests. Home is an animated dashboard with a menu row, a primary action card and horizontally scrolling Recent/Projects sections; create/rename/duplicate/delete are wired. |
| M3 — the editor screen | Implemented, awaiting CI | MVI editor with the reference's panel stack: 16:9 preview, 212dp options tray in 190dp columns, 46dp tool bar and a single-surface timeline (continuous scroll, centred-playhead scrubbing, pinch zoom, trim handles). Device rendering UNVERIFIED. |
| M4 — playback and trimming | Implemented, awaiting CI | Media3 composition playback, seeking/scrubbing, real source durations, 200 ms trim floor and split-at-playhead. Device playback UNVERIFIED. |
| M6 — audio | Implemented, awaiting CI | Per-clip volume, fade-in/out and mute persisted in Room; waveform extraction and timeline drawing; one audio sheet for both Audio and Volume. Device audio and real-file waveform extraction UNVERIFIED. |
| Timeline rebuild | Implemented, awaiting CI | Filmstrip thumbnails, one row per overlay layer, editable layer blocks, drawn transition markers and momentum scrolling. Device frame decoding and touch fling UNVERIFIED. |
| Layer popup | Implemented, awaiting CI | The reference's anchored 160 × 196 dip popup with Media, Effect, Sticker, Text and Handwriting at 24/28/32/28/24 dip. Text is edited in place; sticker guidance and Apply to All are wired. Device sticker drag and handwriting input UNVERIFIED. |
| Create-project screen | Implemented, awaiting CI | Full-screen name/ratio/crop/duration form with a live ratio preview; creating opens the editor and offers the media picker. Device visuals and picker launch UNVERIFIED. |
| M7 — export | Implemented, awaiting CI | Media3 Transformer export with aspect ratio, progress, cancel, gallery copy and the Save and Share sheet. JVM tests cover the empty timeline, ratio effect, unique names and cancel. The real transform and MediaStore write need a device and are UNVERIFIED. |

## What works in M3

- `:feature:editor` now owns the real editor screen. State is `EditorUiState` and every
  intent is an `EditorEvent`, handled by `EditorViewModel`; the composables only receive
  immutable state plus callbacks.
- **Top bar** — back, an inline editable project name, undo/redo (clip-level history) and
  an Export button (export pipeline lands in M7).
- **Preview surface** — a 16:9 frame on the reference's `#282A34` preview background,
  with a centred play/pause control and the playhead time.
- **Timeline** — one `TimelineCanvas`, not a list of clip views. A single `Canvas` inside
  one `pointerInput` draws, in order, the alternating row backgrounds, clip bodies, clip
  content (filmstrip thumbnails / waveforms), transition markers, trim handles, playhead
  and the ruler
  on top. Geometry comes from the measured reference in `:core:ui` (`TimelineTokens`):
  36dp rows with no gutters, 4dp clip corners with a 2dp inset selection border, a 2dp
  rounded frame around the whole surface, and a 16dp bookmark strip with a 70dp marker.
  `scrollPx` is state applied in the draw phase (there is no scroll container), so a drag
  that starts within 12dp of the playhead moves it, within 9dp of a selected clip edge
  trims, on a clip body moves the clip, and anywhere else pans. When the content is wider
  than the viewport the playhead stays centred and the content moves under it; pinch zoom
  (20–400 px/s) keeps that same playhead anchor. The audit behind this is
  `docs/analysis/parity.md`.
- **Options tray and motion** — the options panel is a 212dp-tall row of 190dp columns
  that slides up over 350ms on the reference's decelerate curve while the timeline fades
  beneath it. Closing it gives the 212dp back to the timeline. Destination changes slide
  over 400ms and selected clip handles fade in over 200ms. The timing constants are in
  `EditorMotion`, mirrored by the module's own `res/anim` and `res/animator` resources.
- **Rotation** — the editor resets its orientation to sensor landscape only while the
  editor destination is on screen; the dashboard keeps following the device. Editor
  viewport state (playhead, selection, zoom) is also kept in `SavedStateHandle`.
- **Tool bar** — the reference's six primary tools, each an icon over an 11sp label:
  Media Browser, Layer, Audio, REC, Camcorder and Camera. Media Browser opens the ten
  reference categories (Albums, Artists, Music, Folders, Recorded, SFX, Songs, Genres,
  Short Music, Theme Music) and can launch the system photo picker; REC, Camcorder and
  Camera explain their microphone/camera requirement as stubs. Effect, Transition, Speed,
  Crop and Mix live inside the options tray for the selected clip.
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

On a portrait phone the screen is, top to bottom: a 56dp dark top bar; a wide 16:9
preview (the largest element) with a round play button in the middle; the 212dp options
tray when a tool or clip is open, otherwise hidden; the 46dp tool bar with six
icon-and-label actions; and the timeline filling the remaining height with a ruler, a
video track, and any audio/text tracks below it. Opening the tray shortens the timeline
and dims it; closing it returns the timeline to full height. Everything uses the dark
palette from `SPEC.md` — no purple theme, no default Material blue.

## What works in M6

- `Clip` carries `fadeInMs`, `fadeOutMs` and `isMuted`; the Room entity, mapper and a
  `2 → 3` migration add the columns without destructive fallback.
- `WaveformExtractor` decodes an audio track to 16-bit PCM with `MediaExtractor` +
  `MediaCodec`, buckets it by maximum absolute sample and caches by (uri, buckets). A
  source with no audio track returns an empty list.
- `TimelineCanvas` decodes only visible audio clips, remembers the peaks by uri, and draws
  them in the music/voice colour. Loading clips keep a flat centre line. Muted clips draw
  at 40% with an "M" badge, and fade regions are triangles sized by fade / duration.
- The Audio tool and the selected clip's Mix column show volume (0–200%), fade-in/out
  (0–5000 ms) and a mute switch. Sliders commit once per gesture so each change is one
  undo entry.
- Playback applies per-clip gain with a Media3 `AudioProcessor` and the fade envelope as a
  `player.volume` ramp from the existing frame tick.

## What works in M7

- The editor's Export button opens a **Save and Share** sheet with High/Low bitrate, an
  estimated size and the reference warning line. An empty timeline shows a message and the
  Export button stays disabled.
- `:core:media` gained `ProjectExporter`, which builds one Media3 `EditedMediaItemSequence`
  per derived video lane, applies each clip's trim as a `ClippingConfiguration`, and attaches
  the project ratio through `Presentation.createForAspectRatio(..., SCALE_TO_FIT)`. Lanes
  are composited together, so overlapping clips stay simultaneous instead of concatenating.
- Text, sticker and handwriting layers are drawn to transparent PNGs and added as image
  overlay sequences above the video lanes, positioned by layer start and duration. If a
  layer cannot be rendered, `ExportState.Done` names it in `droppedLayers` rather than
  claiming the file is complete.
- While the transform runs the same sheet shows **Saving...**, a determinate bar, the
  percentage and **Cancel**. Progress is read every 200 ms from
  `transformer.getProgress(holder)`, and cancel calls `transformer.cancel()`, removes the
  partial file and finishes with `Failed("Cancelled")`.
- On completion the temporary mp4 is copied into `Movies/ORBITER`: a pending `MediaStore`
  insert on API 29+, and the public Movies directory plus a `MediaStore` row on API 21–28.
  The sheet then shows **Saved Successfully**, a selectable `content://` uri and **Open**
  (`ACTION_VIEW`). Failures show the error plus the reason verbatim and **Copy**.
- Timeline gaps are emitted with `EditedMediaItemSequence.Builder.addGap`, so a lane with
  holes keeps its real timing instead of failing or shortening the output.

## What works in the timeline rebuild

- `:core:media` `ThumbnailStrip` samples sync frames with `MediaMetadataRetriever`, uses
  `getScaledFrameAtTime` on API 27+ and downscales on older releases. Results are cached
  by `(uri, count, height)` so scrolling and zooming do not decode twice.
- `TimelineCanvas` draws a filmstrip tiled and clipped to each clip's rounded body, and
  leaves the flat kind colour visible until the strip arrives. Requests are made only for
  clips inside the visible window.
- `toTimelineTracks` emits one track per overlay layer after the video and audio tracks,
  ordered by start time, and layer blocks are editable for move and trim. A new
  `MoveLayer` event persists both the time and overlay-row change.
- A transition between adjacent clips has a real duration (0 to half the shorter clip)
  and is painted as the reference's translucent blue range with a border and a badge; its
  width follows that duration. Tapping one selects the clip and opens the Transition tab.
  A zero length removes the marker. The exporter splits a lane at a transition into two
  sequences and ramps the incoming frame with a time-varying `VideoCompositorSettings`;
  Crossfade, Fade to Black, Slide Left, Slide Right and Zoom In are offered. Rendering
  them in a real `Transformer` run is **UNVERIFIED** here; the compositor's alpha and
  anchor values are covered by a JVM unit test. The preview playlist still plays clips
  back to back because ExoPlayer 1.5.1 has no overlapping items.
- A pan that ends with velocity continues under an `Animatable` exponential decay instead
  of stopping dead. Row height remains 36 dp with no gutters.

## What works in the layer popup

- The Layer tool opens the reference's small popup beside the button, not a screen or the
  options tray: 160 × 196 dip with a 104 dip text column and five rows in order — Media,
  Effect, Sticker, Text, Handwriting — at 24/28/32/28/24 dip, separated by 1 dip rules.
- **Text** creates a text layer at the playhead. It is edited in place: the options panel
  holds its text field (44 dip tall, 14 dip radius), colour row, size slider, font row and
  **Apply to All**, which copies colour and size to every text layer in one undo step and
  reports "Applied to all text layers." There is no separate text editor screen.
- **Sticker** creates a sticker and shows the reference's three guidance lines until the
  sticker is first moved. **Handwriting** opens a drawable canvas with colour and width;
  Done rasterises the strokes to a PNG in the cache directory.
- Every inserted layer goes through `AddLayer` at the playhead, lasting
  `Project.defaultLayerDurationMs` (the reference's *Default Duration of a Layer*), stored
  by the `4 -> 5` Room migration with a 3 s default.
- Media and Effect stay in the popup with the reference labels and report that their flow
  is not ready instead of doing nothing silently.
- Every inserted layer gets its own timeline row and an editable block. Undo snapshots
  carry both clips and layers, so adding, deleting or restyling a layer is one step.
- Trim dragging never takes a layer below the 200 ms floor used by clips.

## What works in the create-project screen

- New project no longer creates an unnamed timeline on a tap. The primary card and the
  menu row open a full screen with the reference's seven aspect ratios, a live preview
  frame, and an Advanced section (crop mode, photo length, transition length).
- `Project` gained `defaultPhotoDurationMs`, `defaultTransitionMs` and `imageFit`
  (`ImageFit.FIT|FILL|RANDOM`), persisted through a non-destructive `3 -> 4` Room
  migration and exported as schema `4.json`.
- Blank names fall back to a generated title. Creating a project navigates into the editor
  and launches the system photo picker on the first frame; an editor with no clips shows
  an add-media offer rather than an empty timeline.

## What works in the preview chrome

- The preview is now the reference's `project_editor_main_preview` surface: a rounded
  `#282A34` container with the 32dp expand/collapse control (24dp icon) in its top-right
  corner, a 32dp watermark, and a full-size white shutter overlay.
- Tapping the expand control flips the existing `isFullscreen` state: the preview takes
  the whole window while the top bar, spinner, options tray, tool row and timeline are
  removed; tapping the collapse icon restores them. The preview's size animates over
  250 ms rather than cutting.
- The 56dp `#1E1D28` duration spinner appears under the preview only while a clip is
  selected. One second is a 40dp tick, the current value is centred and read out in
  `mm:ss.S`, a drag changes the selected clip's trim live, and a fling snaps to the
  nearest 0.1 s. A duration past the source clamps to the source instead of producing a
  negative or zero-length clip.
- The 66dp filter-strength slider sits directly above the spinner and is composed only
  when the selected clip has an effect; moving it updates the same `EffectSpec.intensity`
  the effects sheet edits.
- The transport row inside the preview has a `Capture` action. Capture copies the current
  frame through `PixelCopy` (API 24+) into `Pictures/ORBITER` and flashes the shutter
  (alpha 1 to 0 over 180 ms). Starting playback on a transition flashes the same overlay.
- When the preview, spinner and a usable 240dp timeline cannot all fit, the spinner strip
  is dropped first so the timeline keeps the space.

## What works in the media browser

- The Media Browser tool now opens a full-screen surface above the editor. Its top bar has
  back, the ORBITER mark, the current category title, a sort menu (Newest / Oldest / Name),
  a menu button carrying a dot while a filter is active, and close. The back arrow, close
  button and system back all return to the editor.
- The ten reference categories sit in a horizontally scrolling strip of 50 dp cells, icon
  above a 9 sp label, in the reference order. **Folders** shows the device's MediaStore
  video and image items; **Recorded** shows recorded video. Albums, Artists, Music, SFX,
  Songs, Genres, Short Music and Theme Music show the reference message
  `(no tracks to show)` centred, not a blank grid.
- The grid uses `LazyVerticalGrid` cells of exactly 120 x 70 dp at 4 dp spacing. A cell
  fills with a centre-cropped thumbnail, a 16 dp content-type glyph bottom-left, the
  duration bottom-right at 10 sp, and a premium mark when the item carries one. Selection
  draws a 40% black dim with a 2 dp accent outline.
- Tapping toggles multi-select. The bottom bar shows the selection count and Add; adding
  inserts the chosen items at the playhead in selection order, back to back, as one undo
  step.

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
- `EditorStructureTest`: the six-tool row order, the ten Media Browser categories, the
  five selected-clip options and the timeline-height change when the tray closes.
- `PreviewChromeTest` and `DurationSpinnerViewModelTest`: no spinner without a selection,
  the spinner's clip duration, the effect-only filter slider, fullscreen hiding the
  timeline/tool row, and the duration clamp at the source and at the trim floor.
- `ProjectExporterTest` and `ProjectExportLanesTest`: an empty timeline fails before an
  engine is created, the composed presentation carries the requested ratio, two exports in
  the same millisecond get different names, cancelling returns `Failed("Cancelled")` after
  deleting the partial file, overlapping clips become separate sequences, a shared lane
  keeps both items, a gap in a lane does not throw, and a layer is either an overlay
  sequence or named as dropped. An actual transform cannot run on the JVM, so it is not
  asserted here.

### UNVERIFIED

The dashboard and editor could not be exercised on an emulator or physical device in this
environment. The Compose screens compile and are wired into `MainActivity`, but the
following runtime behaviours are **UNVERIFIED**:

- Rendering the rebuilt home dashboard, its shimmer, section stagger and press springs on a device.
- Creating a project from the primary card and navigating into the editor.
- Long-press rename / duplicate / delete dialogs against the on-disk Room database.
- **Editor screenshots** — no emulator is available here, so no M3 screenshots could be
  captured. The expected layout is described in the "Editor layout" section above.
- Opening the system photo picker and inserting a clip at the playhead.
- The single-surface timeline's gesture arbitration (playhead → trim edge → clip body →
  pan), centred-playhead scrubbing, pinch zoom about the playhead, and trim/move previews
  on a real touch screen.
- The 2dp container frame, 16dp/70dp bookmark marker, filmstrip thumbnails and handle
  fade-in as drawn by `TimelineCanvas`.
- Real video frame decoding and fling momentum need a device; neither could be observed in
  this environment and are **UNVERIFIED**.
- The transition marker's tap target and the overlay-layer drag between rows need a touch
  device and are **UNVERIFIED**.
- The 350ms options-tray slide and timeline fade, the 400ms destination slide into the
  editor, and the recording/camera stubs on a device.
- Rotating the device on the dashboard and inside the editor, including the landscape-only
  editor orientation and `SavedStateHandle` restoration after process death.
- Compose animation/preview of the timeline at different pixel densities.
- **Layer popup** — the popup geometry, row heights, text field and Apply to All are
  covered by JVM tests. Dragging a sticker on the preview (and therefore the moment its
  guidance disappears), handwriting rasterisation and the anchored popup position need a
  device and are **UNVERIFIED** here.
- **M4 playback** — no emulator is available here, so composing and playing the Media3
  sequence, the visible video surface, seeking/scrubbing and audio output are **UNVERIFIED**.
  The code is wired to the Media3 1.5.1 `CompositionPlayer` and reads correctly, but the
  preview was not observed on a device.
- **M6 audio** — no real media file is available in this tree, so waveform extraction was
  not run against a real source; it is covered by a synthetic-buffer bucketing test and the
  fade math tests. Audio gain/fade playback, the 40% mute rendering and the fade triangles
  need a device and are **UNVERIFIED**.
- **M7 export** — no real transform can run on the JVM and no emulator is available here,
  so the Media3 encode, lane compositing, image-overlay layer rendering, the 200 ms
  progress driving a real transform, the `MediaStore` insert on API 29+, the legacy
  public-directory path and the `ACTION_VIEW` result are **UNVERIFIED**. A long export can
  also be interrupted when the app goes to the background; a foreground service is the
  follow-up and no `WakeLock` is held.
- **Preview chrome** — the JVM tests cover the spinner appearing only with a selection, the
  effect-only filter slider, the fullscreen layout and the duration clamp. The 250 ms
  preview resize, spinner drag/fling feel, shutter flash and the `PixelCopy` write to
  `Pictures/ORBITER` need an emulator or device and are **UNVERIFIED**.
- **Media browser** — JVM tests cover the ten categories, the 120x70/4 dp tokens, the empty
  message and batch add/undo. The MediaStore query, runtime media permissions, real
  thumbnail decoding, touch selection and the full-screen overlay on a device are
  **UNVERIFIED**.
