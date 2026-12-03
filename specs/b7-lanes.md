Lane the video clips by overlap, so a project can hold more than one video layer, and make a
vertical drag mean what it looks like.

**This is the defect the owner named first**: "التايم لاين مش بيدعم أكتر من طبقة تحت بعض" — the
timeline cannot show more than one layer stacked.

**Do not run Gradle.** Own `feature/editor/EditorContract.kt` and its tests. Do not open
`/home/zerops/rea/work/dec/res/values/strings.xml` — it is 230 KB and reading it whole will kill
this run. Nothing you need is in there.

## The cause, precisely

`EditorContract.kt`:

```kotlin
val video = filter { it.trackIndex <= 0 }
    .sortedBy { it.startMs }
    .map { it.toTimelineBlock(TimelineStyle.VIDEO) }
...
add(TimelineTrack(key = "video", style = TimelineStyle.VIDEO, blocks = video))
```

Every clip with `trackIndex <= 0` goes into **one** `TimelineTrack`. Two video clips that overlap
in time therefore render on top of each other in the same 36 dp row. There is no way to see, let
alone drag, a second video layer. Audio is already grouped by `trackIndex`; video is not.

## Part one: lane by interval, not by a stored index

Assign video clips to lanes the way a calendar places overlapping meetings:

1. Sort by `startMs`, then by `id`, so the result is deterministic.
2. Keep a list of lanes, each holding the end time of its last clip.
3. For each clip take the **first** lane whose last end is `<= clip.startMs`; if none is free,
   open a new lane.
4. Emit one `TimelineTrack` per lane, keyed `video-0`, `video-1`, …, in lane order.

Clips that touch exactly (`next.startMs == previous.endMs`) share a lane: adjacent is the common
case and must not waste a row.

`Clip.trackIndex` stays what it is for **audio**. For video the lane is **derived, not stored** —
`trackIndex` is not a video lane number and must not be read as one.

Add a pure function, testable without Compose:

```kotlin
internal fun List<Clip>.videoLanes(): List<List<Clip>>
```

## Part two: a vertical drag has to mean something

`MoveClip(clipId, newStartMs, newTrackIndex)` currently writes `trackIndex`, which for video no
longer selects a row — so the gesture would appear to do nothing, which is worse than not having
it.

Give video its own placement path: `MoveClip` for a video clip means **"put this clip at this
time, on this lane"**, so:

- if the lane number is unchanged, behave exactly as today (a horizontal drag)
- if the lane number changes, find a start time on the target lane that does not overlap what is
  already there: prefer the requested `newStartMs`, then the nearest free gap on that lane
- if the target lane is fully occupied, refuse the move and leave the clip where it was — the
  caller's optimistic update must be corrected by the emitted state, and a test must prove the
  clip did not silently land on top of another

Keep audio on its current `trackIndex` behaviour; only video changes.

## Part three: every lane must be visible

`TimelineCanvas` sizes itself to the track count. Confirm the lane count flows through and that
lanes past the third are reachable — the canvas scrolls vertically rather than clipping them.

## Tests

In `EditorContractTest.kt` (create it if absent):

- clips at 0–4 s, 2–6 s, 5–9 s produce **two** lanes: the first holds clips 1 and 3
- four mutually overlapping clips produce **four** lanes
- two adjacent clips (0–4 s, 4–8 s) produce **one** lane
- an empty list produces no lanes
- the same clips in a different input order produce identical lanes
- one track per lane, keyed `video-0`, `video-1`
- a one-lane project still produces exactly one track, so nothing regresses
- moving a clip to a lane it would overlap is refused and the clip stays put
- moving a clip to a free slot on another lane succeeds and lands at that slot

The bite: if lane assignment is removed and everything drops back into one track, the first two
must fail. If the collision refusal is removed, the refusal test must fail.

## Gate

Commit:

```
fix(timeline): lane the video clips by overlap so layers stack
```

Body: the algorithm in three lines, the lane count for each case above, and the sentence that
`trackIndex` is not a video lane.
