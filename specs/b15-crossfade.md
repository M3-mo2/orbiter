Build the crossfade for real. Two previous attempts concluded it was impossible; both were wrong
about one detail, and the detail is the whole feature.

**Do not run Gradle.** Own `core/media`. Do not touch `feature/editor`.

## What was concluded, and why it is wrong

b11 said: *"`AlphaScale` takes a fixed float with no presentation-time function, `OverlayEffect`
only places a texture, and ExoPlayer plays a list sequentially with no overlap."* Every sentence is
true and the conclusion does not follow, because neither attempt looked at
`VideoCompositorSettings`:

```java
public interface androidx.media3.effect.VideoCompositorSettings {
  Size getOutputSize(List<Size>);
  OverlaySettings getOverlaySettings(int inputId, long presentationTimeUs);   // ← time
}
```

`getOverlaySettings` is **called per frame with the presentation time**, and the
`OverlaySettings` it returns carries `alphaScale`, `overlayFrameAnchor`, `scale` and
`rotationDegrees`. That is a time-varying composite: exactly what a crossfade needs, and what a
slide needs.

`Transitions.kt` currently says, in a comment, that `Composition` is "for audio alignment only".
That is false — `Composition` exists in `media3-transformer` 1.5.1 and takes several
`EditedMediaItemSequence`s that are composited.

## The bug, concretely

`EditedMediaItemSequence` requires non-decreasing timestamps within one sequence. A crossfade
needs two clips to exist at the same instant, so:

- normal region: one sequence, one track
- transition region: **two sequences**, held in a `Composition`, with the first sequence padded so
  the second starts at its transition point, and a `VideoCompositorSettings` whose
  `getOverlaySettings(0, t)` returns alpha 1 and whose `getOverlaySettings(1, t)` returns alpha
  ramping 0→1 across the transition, plus whatever translation the transition's direction needs

## Task

1. Give the export a way to produce a `Composition` instead of a single sequence when any clip
   carries a transition duration above zero. Leave the single-sequence path untouched for the
   common case — it is simpler and it works.
2. Implement the time-varying `VideoCompositorSettings` for the transition kinds that exist in the
   `TransitionType` enum. Ramp alpha for the fade kinds; ramp `overlayFrameAnchor` x for a slide.
3. Test the compositor directly, without a device: build the composition for a project with a 500 ms
   crossfade and assert that `getOverlaySettings(1, t)` returns alpha 0 at t=0, 0.5 at t=250 ms and
   1 at t=500 ms, and that outside the transition window it returns 0 and 1 at the right ends.
   That test is the feature: it proves the thing a screenshot cannot.
4. Restore to the picker every transition this makes real, and only those.
5. Correct the comment in `Transitions.kt` that says `Composition` is audio-only, and say in the
   commit body that b11's conclusion was wrong and on which API.

## If it does not work

If `Composition` cannot mix two sequences with different start offsets, or `Transformer` refuses a
composition whose sequences have unequal durations, report the exact exception and the API you
called. Do not fall back to a marker. But do not declare it impossible from reading class names
alone — build the composition object and ask it, in a unit test, because that is how this was
settled wrongly twice.

## Gate

Commit:

```
feat(media): a crossfade through a time-varying compositor, and the correction it deserves
```

Body: the `VideoCompositorSettings` signature, what b11 got wrong, and the alpha values the test
asserts at the three points.
