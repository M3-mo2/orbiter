Fix **two concrete defects** in the editor. Both are visible on a real device; neither is
a new feature.

**Do not run Gradle in this container.** There is not enough memory. GitHub Actions builds
and tests. Write code that reads correctly, then commit.

---

## Defect 1 — a clip cannot be moved

Right now a clip is fixed where it was inserted. Dragging it does nothing. In any editor
of this class a clip is dragged along its track to change when it starts, and dragged
vertically to a different track.

### What to build

Add a **`MoveClip`** event to `EditorEvent`:

```kotlin
data class MoveClip(
    val clipId: String,
    val newStartMs: Long,
    val newTrackIndex: Int,
)
```

In `EditorViewModel`:
- clamp `newStartMs` to `>= 0`
- clamp `newTrackIndex` to `0 until trackCount`
- refuse the move when it would overlap another clip on the target track — instead snap to
  the nearest free position (the end of the clip to the left, or the start of the clip to
  the right), whichever is closer to the requested position
- write through to the repository so the move survives a reopen
- the move must be part of the undo history as one entry, not one per drag frame

In `EditorTimeline` composable:
- the selected clip block responds to `detectDragGestures` (not a `clickable`)
- dragging horizontally changes the start time: `deltaPx / pixelsPerSecond * 1000`
- dragging vertically by more than one track height retargets the track
- while dragging, the block follows the finger and shows a 1.15x lift (via
  `graphicsLayer` scale) and a stronger accent border; the playhead does **not** follow
- on drag end, emit one `MoveClip` with the final position — **not** an event per frame
  (this is what keeps undo usable)
- a tap without movement still selects the clip; distinguish tap from drag with
  `detectDragGestures` + a movement slop of 8dp

## Defect 2 — rotating the device breaks the screen

This is measured, not guessed. The shipped editor this project is modelled on declares,
per activity:

```
HomeScreenActivity      configChanges="orientation|screenSize"          screenOrientation="sensorLandscape"
ProjectEditorActivity   — none declared                                screenOrientation="sensorLandscape"
PreviewPlayActivity     configChanges="orientation|screenSize"          screenOrientation="sensorLandscape"
ExportAndShareActivity  configChanges="orientation|screenSize|uiMode"   screenOrientation="sensorLandscape"
```

Two decisions follow, and the project currently makes neither.

### a — the editor is a landscape surface, but only the editor

The editor, preview and export screens are held to landscape. Everything else
(the dashboard, dialogs) follows the device. Do it in the manifest, not at runtime:

```xml
<!-- app/src/main/AndroidManifest.xml -->
<activity
    android:name=".MainActivity"
    android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode"
    android:exported="true"
    android:theme="@style/Theme.Orbiter">
```

and set the editor's orientation in code only when the editor is on screen — the
dashboard must still rotate freely, and forcing it in the manifest locks the whole app.

Use `androidx.activity`'s orientation API if the version in the catalog has it; otherwise
set `requestedOrientation` on the window in `onCreate` of the editor destination and reset
it in `onDispose`. Whatever you choose, **state the mechanism in a comment** — a reader
must be able to tell why the whole app is not locked.

### b — a rotation must not destroy editor state

`configChanges` means the activity is not recreated, so anything held in the composable
survives. But do **not** rely on that alone:

- `EditorViewModel` state must survive configuration change on its own — a `SavedStateHandle`
  carrying `projectId`, playhead position, selection id and `pixelsPerSecond`
- `StateFlow` in the ViewModel, collected with `collectAsStateWithLifecycle`
- the timeline's scroll offset must be preserved with `rememberSaveable`, not `remember`
- **every** `remember { mutableStateOf(...) }` in `EditorTimeline` that holds user-facing
  state becomes `rememberSaveable`

Search the feature module for `remember {` and justify each one that stays: frame-local
animation state may stay, anything the user can observe must survive.

### c — the layout must not collapse in portrait

Even with the editor held to landscape, the dashboard rotates. Check both screens in both
orientations:
- the preview keeps 16:9 and a minimum height of 180dp
- the timeline never goes below 3 visible tracks tall
- the tool tray scrolls horizontally rather than wrapping or clipping
- no fixed `width`/`height` in dp on a container that must fill the screen — use
  `fillMaxSize`, `weight`, and `aspectRatio`

## Gate

The code reads correctly: every import resolves, every symbol exists in the pinned version.
Commit:

```
fix(editor): drag a clip to move it, and survive a rotation
```

In the commit body, list the manifest attributes you added and say which screens are held
to landscape and why.
