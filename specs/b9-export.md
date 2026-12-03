Make export produce what the timeline shows: every video lane composited, and every text, sticker
and handwriting layer drawn over it.

**Do not run Gradle.** Own `core/media/ProjectExporter.kt` and its tests. Do not touch
`feature/editor` — the editor is being edited by a parallel run.

## The defect

`ProjectExporter.export(clips, aspectRatio, onState)` receives clips only:

```kotlin
.sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.trackIndex })
val sequence = EditedMediaItemSequence(editedItems)
val composition = Composition.Builder(sequence)
```

Three consequences, all wrong:

1. **One sequence.** Every clip goes into a single `EditedMediaItemSequence`, so overlapping clips
   are concatenated in time instead of composited. The timeline now assigns overlapping clips to
   **lanes** (`EditorContract.videoLanes()`), and export knows nothing about that.
2. **Layers vanish.** `grep -c 'Layer' ProjectExporter.kt` returns **0**. Text, sticker and
   handwriting layers appear in the preview and in the timeline and then do not exist in the file.
3. The API has no way to receive them, so this is not a bug that can be fixed inside the existing
   signature.

`Composition.Builder` accepts a list of sequences, which is what a composited export needs:

```
public Composition$Builder(java.util.List<EditedMediaItemSequence>)
public Composition$Builder(EditedMediaItemSequence, EditedMediaItemSequence...)
public Composition$Builder setVideoCompositorSettings(VideoCompositorSettings)
```

## Deliver

### 1. The signature

```kotlin
suspend fun export(
    clips: List<Clip>,
    layers: List<Layer>,
    aspectRatio: AspectRatio,
    onState: (ExportState) -> Unit,
): Result<String>
```

Update every caller. If a caller has no layers, it passes `emptyList()` — do not add an overload
that makes the old wrong behaviour the convenient default.

### 2. One sequence per video lane

Partition `clips` with the same rule the timeline uses. Do not re-implement it divergently: the
lane rule is "first lane whose last clip ends at or before this one starts, a new lane otherwise,
touching clips share a lane". Put that rule in **one** place both callers use, or if
`feature:editor` owns it and you may not touch that module, copy the twelve lines into
`core:media` with a comment stating the two must agree and a test that pins the behaviour.

Build one `EditedMediaItemSequence` per lane and pass them all to
`Composition.Builder(sequences)`.

**A lane with a gap must not fail.** `EditedMediaItemSequence` rejects gaps unless told otherwise —
check the 1.5.1 API for the gap option and use it, or pad the lane. An export that crashes on a
layered timeline is the exact failure this project has already shipped once.

### 3. Layers

Text, sticker and handwriting layers become overlay sequences above the video lanes. In 1.5.1 that
means a sequence of `EditedMediaItem`s built from a **bitmap** overlaid for the layer's duration,
positioned by its own timing. If the media3 overlay path cannot carry a layer this round, then the
honest outcome is: export the video lanes correctly, and **return a state that names the layers it
could not draw** — `ExportState.Done` must not claim a complete export while silently dropping
layers. Say in the report which of the two you built and quote the API you used.

### 4. Tests

- two overlapping clips produce **two** sequences, and their durations both appear in the output
  composition
- three clips where two share a lane produce two sequences and the shared lane has two items
- a lane with a gap does not throw
- a project with no layers exports exactly as before
- a project with a text layer either draws it or reports it as dropped — never neither
- the lane partitioning in `core:media` gives the same lanes as the editor's for the five cases:
  overlapping, adjacent, empty, four-way overlap, reordered input

The bite: if the single-sequence line is restored, the first two tests must fail.

## Gate

Commit:

```
fix(export): one sequence per video lane, and layers either composited or reported
```

Body: which lane rule you use and where it lives, whether layers are composited or reported, and
the API you used to overlay or to report.
