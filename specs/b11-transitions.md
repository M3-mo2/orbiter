Make a transition do something, or say plainly that it is a label.

**Do not run Gradle.** Own `core/media` and `feature/editor/EffectsSheetModel.kt`. Do not touch
`EditorContract.kt`'s data classes.

## What is true today

`TransitionType` exists with five values, the effects sheet lists them, and the timeline draws a
transition marker between two clips when either has one. Grepping the production sources for the
type outside the sheet returns **only the sheet**:

```
feature/editor/EffectsSheetModel.kt:41  TransitionOption(TransitionType.CROSSFADE, "Crossfade", usesCrossfade = false)
```

and `ProjectExporter` and `TimelinePlaylistFactory` contain the word `transition` **zero times**.
So a transition is currently a label on a marker: the clips stay butt-joined in the preview and in
the file. `FADE_TO_BLACK` and `CROSSFADE` are certainly not real, whatever the README said.

Note the `usesCrossfade` flag in the sheet: `CROSSFADE` and `FADE_TO_BLACK` are `false`, the three
that cannot work are `true`. That reads backwards from its name and is worth one line of
explanation in your report — either it means something I have not understood, or it is inverted.

## What this task is

The honest scope, in this order:

### 1. Make the **duration** real

A transition has a length. The reference exposes it: `transition_time_n` = `%1$ss`, and its create
dialog calls it "Default transition duration". Whatever else is impossible, the timeline must know
how long a transition is and must not let it exceed the shorter of the two clips — the reference
has a string for that refusal: `transition_no_space` = "Unable to apply tran…".

Add the duration to the model (a per-clip field is acceptable; a `TransitionSpec` is better), with
a floor of 0 and a ceiling of half the shorter adjacent clip, and a test for the refusal.

### 2. Make the preview show it

For a crossfade on two adjacent clips, `TimelinePlaylistFactory` can overlap them by the
transition duration and fade the second in with `AlphaScale` over that span — the same effect the
export now uses for clip opacity, so there is one mechanism and not two. If overlapping two
`MediaItem`s in one `ExoPlayer` playlist is not possible, then say so with the API you checked and
do not fake it.

### 3. Make the export show it

`ProjectExporter` builds one sequence per lane, so two adjacent clips in one lane cannot overlap
inside a sequence. Check whether media3 1.5.1 offers a transition mechanism at all — look in
`androidx.media3.transformer` for a class whose name contains `Transition`, and in
`androidx.media3.effect` for `AlphaScale`, `OverlayEffect`, `BitmapOverlay` and `DrawableOverlay`.
If the only way to crossfade in this version is to composite two sequences with a time-varying
`AlphaScale`, then that is the work; if there is no such path, report it and stop rather than
leaving a marker that implies one.

### 4. Make the labels honest

`TransitionType` keeps only what works. If only the duration is real this round, then the sheet
shows one row — the duration — and the three impossible transitions are removed from the list
rather than presented and ignored, because a picker that does nothing is the exact failure this
project keeps finding.

## Tests

- a transition duration longer than the shorter adjacent clip is refused with a result that names
  the reason
- a duration of 0 removes the transition
- the timeline marker's width follows the duration
- whatever the preview and export do, one test asserts it at the boundary the user sees — the
  playlist items' start times for the preview, the composition's sequences for the export
- the sheet offers exactly the transitions that are implemented

The bite: if the transition type goes back to being a label with no effect on the playlist, the
preview test must fail.

## Gate

Commit:

```
fix(transitions): they have a duration, and a picker only offers what works
```

Body: the four findings — duration, preview, export, labels — with the media3 API you checked for
each, and the `usesCrossfade` question answered.
