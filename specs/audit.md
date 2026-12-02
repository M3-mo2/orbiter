Audit how far ORBITER is from the reference, and fix the editor's motion and structure to
match it.

**Do not run Gradle here.** GitHub Actions is the build.

## The evidence you may read

`/home/zerops/ref-km/` holds 87 files extracted from the reference app (KineMaster 6.0.3):
the editor's layouts and its animation resources. **Read them. Do not copy them into this
repository** — they are third-party property, and this repo is public. Extract *facts* from
them (structure, dimensions, durations, interpolators, draw order) and write your own code.
Quoting a number in a comment with its source file name is fine; pasting XML is not.

Also read `docs/analysis/timeline.md`, which already has the measured `dimens` values.

## What is wrong today (the owner's report)

> "This is not copied from KineMaster. The movement, its directions, and the app's spirit are
> not copied. I want everything copied from it."

He is right. The current timeline is a `LazyRow` of clip blocks. The reference is not.

**Fact, from `project_editor_timeline.xml`:** the whole timeline is *one custom drawing
surface* — a `RoundedFrameLayout` (`rfCornerRadius=2dip`) wrapping a single `TimelineView`
plus a fixed-height (16dp) bookmark container holding a 70dp bookmark. There is no list of
views. Everything — tracks, clips, thumbnails, handles, playhead, ruler — is drawn on one
canvas, and every gesture is handled by that one view.

That architectural difference is why the current editor does not feel like the reference: a
list gives you per-item animations and a scroll that belongs to the list, while one surface
gives you a continuous scroll, a playhead that everything moves under, and drags that never
fight a scroll container.

## Part 1 — the audit (write it first, commit it, then act)

Produce `docs/analysis/parity.md` with these sections, each claim carrying the reference file
it came from:

1. **Animation inventory.** For every animation in `/home/zerops/ref-km/` that belongs to the
   editor (ignore `abc_*`, `design_*`, `mtrl_*`, `btn_*`, which are library defaults): the
   element it animates, its duration, its interpolator, and which direction it moves. Present
   as a table.
2. **Layout structure.** For `project_editor_timeline.xml`, `timeline_track.xml`,
   `timeline_item_secondary*.xml`, `timeline_item_transition.xml`: the view hierarchy, each
   view's role, and its fixed dimensions. Present as a tree per file.
3. **Motion behaviours you can infer** from the layouts and anim resources: what slides, from
   where, over how long. Say explicitly which inferences are certain and which are guesses —
   a guess labelled as a guess is useful, an unlabelled one is not.
4. **A gap list**: every one of the above that ORBITER does not do today, in one line each.

Then answer, in one paragraph: **is a list-based timeline salvageable, or does parity require a
single drawing surface?** Give the reasoning from the evidence, not from taste.

## Part 2 — rebuild the timeline as one surface

If your audit says the surface is required (it will), do this in the same task:

Create `feature/editor/.../timeline/TimelineCanvas.kt`:

- a single `Canvas` inside one `Modifier.pointerInput` block, drawing, in this order:
  row backgrounds (alternating), clip bodies, clip content (a thumbnail strip placeholder is
  fine), trim handles on the selected clip, the playhead line, then the ruler on top
- scrolling is **not** a scroll container: keep `scrollPx` in state, apply it in the draw
  phase, and change it from the drag gesture in the same `pointerInput` that handles clip
  drags. Gesture priority: a drag that starts within 12dp of the playhead moves the playhead;
  within 9dp of a selected clip's edge trims; on a clip body moves the clip; elsewhere pans.
- the playhead stays visually centred once the timeline is longer than the viewport, and the
  content moves under it — this is the behaviour that makes the reference feel the way it does
- pinching zooms about the playhead, not about the centre of the viewport
- all geometry from `TimelineTokens`; add a `cornerRadius = 2.dp` for the whole timeline
  container and a `bookmarkWidth = 70.dp`, `bookmarkHeight = 16.dp` pair for the top marker,
  both from the evidence

Delete the old `LazyRow`-based timeline composable rather than leaving both.

## Part 3 — the app's motion

Add the editor's motion as **your own** `res/anim` and `res/animator` resources in
`feature/editor`, matching the durations and interpolators you found in Part 1 — the same
timing, your own files. At minimum:

- the tool tray and the bottom sheets enter and leave the way the reference's do
- a selected clip's handles fade in rather than appear
- opening the editor from the dashboard is a slide, not a cut

Wire them through `AnimatedVisibility` / `Transition` in Compose, so they are real motion and
not XML props on an `Activity`.

## Gate

Code reads correctly. Commit `docs/analysis/parity.md` **first**, then the rebuild:

```
docs: the parity audit against the reference
feat(timeline): one drawing surface, and the reference's motion
```

In the commit body state the audit's verdict on list-vs-surface, and list every animation you
added with the reference file it mirrors.
