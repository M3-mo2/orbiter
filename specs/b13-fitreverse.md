Make Reverse and Image Fit do what they claim, or remove them.

**Do not run Gradle.** Own `core/media` and `feature/home/CreateProjectScreen.kt`. Do not touch
`feature/editor` — a parallel run is in that directory.

## The grep

Both of these are complete except for the part that produces output:

| feature | what exists | what is missing |
|---|---|---|
| **Reverse** | `Clip.isReversed`, `SetClipReversed`, a checkbox in the clip options panel, the value carried into `TimelineBlock` and back | every read of it is in the editor's own state plumbing. Neither `TimelinePlaylistFactory` nor `ProjectExporter` names it. Reverse is a checkbox. |
| **Image Fit** | `Project.imageFit`, `ImageFit.FIT/CROP` offered in the create dialog, persisted and mapped | `grep -c imageFit ProjectExporter.kt` is 0, and nothing that renders reads it. The setting is stored and ignored. |

## Task one: Image Fit

This is the easier of the two and it is a presentation decision, which media3 already models:
a photo or video that does not match the project aspect ratio is either letterboxed (**fit**) or
filled and cropped (**crop**). Check `Presentation` in `androidx.media3.effect` for the layout
constants — the exporter already uses `LAYOUT_SCALE_TO_FIT` in one place; the crop counterpart is
what this needs.

- export: the setting selects the presentation mode for the composition
- preview: the same choice reaches the player, so the phone does not disagree with the file
- test: exporting with `CROP` and with `FIT` produces different presentation settings, asserted on
  the built composition rather than on the model

If the 1.5.1 `Presentation` API offers no crop mode, say which constants exist and stop.

## Task two: Reverse

Check media3 1.5.1 for reverse playback. Look for `setReverse`, `REVERSE`, or a `SpeedProvider`
with negative values on `EditedMediaItem` or `MediaItem.Builder`. Two honest outcomes:

**A.** If the API can play a clip backwards, apply it in both the factory and the exporter, and
test that a reversed clip's edited item reports it.

**B.** If it cannot — a common limitation, because decoding backwards needs frame reordering — then
Reverse cannot work in this version. In that case **remove the checkbox** from the clip options
panel or disable it with a reason that names the API limitation, exactly as the transitions were
handled. A checkbox that stores a boolean nobody reads is the defect this project keeps finding.

State plainly which outcome you built and quote the API you inspected.

## Tests

- the presentation mode differs between a FIT project and a CROP project, asserted on the
  composition the exporter builds
- a project with one photo in each mode exports twice with the right settings
- whichever Reverse outcome: either the edited item reports the reversal, or the control is not
  offered, and a test asserts that the sheet and the implementation agree

The bite: if the presentation mode stops being read from the project, the first test must fail.

## Gate

Commit:

```
fix(media): the project's image fit reaches the file, and Reverse tells the truth
```

Body: the `Presentation` constants available in 1.5.1, and which of A or B you built for Reverse.
