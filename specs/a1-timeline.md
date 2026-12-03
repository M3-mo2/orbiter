Make the timeline look and behave like the reference. This is the single most important
milestone so far: the owner's complaint is that the timeline is "a weak grey line, one layer
deep, not smooth, no thumbnails".

**Read `docs/reference/layout-tree.md` and `docs/analysis/timeline.md` first.** They are
generated from the shipped reference and contain every number you need.

**Do not run Gradle.** The parent builds and tests; write code that compiles first time.

## The six defects, and the fix for each

### 1. Thumbnails — a clip must show its content

Today a clip is a flat coloured rectangle. The reference draws a **filmstrip**: frames
sampled from the source, tiled across the clip width.

- `:core:media` — `ThumbnailStrip`:
  ```kotlin
  suspend fun frames(context: Context, sourceUri: String, count: Int, thumbHeightPx: Int): List<Bitmap>
  ```
  `MediaMetadataRetriever.getFrameAtTime(us, OPTION_CLOSEST_SYNC)` at even intervals across
  the clip's trimmed range. Cache by `(uri, count, height)`; the second call must not
  re-decode.
- `TimelineCanvas` draws them tiled, clipped to the clip's rounded rect, at the clip's
  height minus the 2 dp border inset. While loading, draw the flat colour — never a hole.
- One request per (clip, visible bucket). Do not decode a 4 K frame for a 40 px slot:
  `getScaledFrameAtTime(us, OPTION_CLOSEST_SYNC, w, h)` where available (API 27+), else
  downsample after decode.

### 2. Every layer gets its own row

Today `toTimelineTracks` collapses **all** overlay layers into one `TimelineTrack`. The
reference gives each layer its own track so a user sees how many elements are stacked.

- one track per layer, ordered like the reference: video first, then audio tracks, then
  overlay layers by start time (earlier on top)
- the row keeps its kind colour from `docs/analysis/timeline.md`
- a layer track's block is draggable along time and between overlay rows, exactly like a
  clip (`MoveLayer` event)

### 3. Layers become editable

`editable = false` on a layer block means it cannot be selected, trimmed or moved. Make it
`true` for move and trim; keep `delete` and `duplicate` as separate events.

### 4. Transitions are drawn, not implied

The reference draws a transition marker **between** two clips: `timeline_transition_area`
`#664A90E2` with a `#33FFFFFF` border, a 34 dp button for a large one and 20 dp for a small.
Today the transition only exists as data.

Draw it in `TimelineCanvas` after the clip bodies: the overlap region between clip *n* and
clip *n+1* filled with the transition colour and a small badge. Tapping it opens the
transition tab. A clip with no transition shows nothing — the reference does not decorate
every boundary.

### 5. The scroll must be as smooth as the reference

The reference keeps `scrollPx` in the draw phase and never allocates in `onDraw`. Check ours:

- no `remember` inside the draw lambda
- no `list.*.map {}` allocation per frame: precompute the visible block list once per
  (state, scroll bucket) and reuse it
- thumbnails decode off the main thread; a cache miss draws the flat colour
- verify the fling: `Animatable` with a decay spec, not a fixed step per frame

Fling on the surface: a drag that ends with velocity continues to scroll and decays. If
this is missing today, add it — the reference always has momentum.

### 6. Density and rhythm

Re-check every value against `docs/analysis/timeline.md`. In particular the timeline must be
**dominated by the rows**: a phone in landscape should show six or seven 36 dp rows, not two
fat ones. If a row is taller than 36 dp anywhere, that is a bug.

## Gate

Commit:

```
feat(timeline): thumbnails, one row per layer, drawn transitions, momentum
```

In the body: which of the six defects you fixed and which you could not, and why. Be exact;
an unfixed item named honestly is worth more than a claim that does not hold.
