Make the four disabled clip options real, or prove they cannot be — three of them already have their
engine and are disabled by mistake.

**Do not run Gradle.** Own `core/media` and `feature/editor/{EditorViewModel,ClipOptionsPanel}`.
Do not touch `EditorContract.kt`'s data classes or `TimelineCanvas.kt` without saying why.

## What I found, and the one excuse that was invented

The panel disables four rows with stated reasons. Checking each reason against the tree:

| row | the reason written in the code | the truth |
|---|---|---|
| **Opacity** | "the preview cannot composite clip alpha yet" | the clip stores `opacity`, `SetClipOpacity` is handled in the ViewModel with undo, and the Effects sheet already exposes it. What is missing is **export**: `ProjectExporter` writes `Effects(emptyList(), videoEffects)` — the audio list is empty and no video alpha is applied. |
| **Fade** | "the audio sheet owns clip fades for now" | `TimelineBlock` has `fadeInMs`/`fadeOutMs`, `SetClipFadeIn`/`SetClipFadeOut` are events, and `core/media/AudioFade.kt` computes the ramp and has a test — but nothing calls it. |
| **Layer** | "the overlay compositor cannot reorder layers yet" | **wrong.** `moveLayer` already maps a track index to `zIndex` and persists it. This row is disabled for no reason. |
| **Animation** | "not ready" | true — nothing exists. |

So this task is mostly "finish the wire", not "build four features". Where it is genuinely missing,
the honest outcome is to say so, not to invent a second implementation.

## Deliver

### 1. Export the volume and the fades

`ProjectExporter` currently passes an empty audio-effects list. Build one per clip:

- a `GainProcessor` at the clip's `volumePercent` (mute means zero)
- if `fadeInMs > 0` or `fadeOutMs > 0`, a gain ramp over those spans, shaped by
  `AudioFade` — use the class that already exists rather than a second ramp implementation, and
  if its API does not fit, change that API and say so

The preview path already does this through `GainAudioProcessor` and `GainRenderersFactory`; the
export must reach the same numbers. A test asserts that a clip at 50% volume and a clip with a
500 ms fade produce audio effects whose parameters match, and that a clip at default settings
produces none.

### 2. Export the opacity

A clip's `opacity < 1` must composite. In media3 1.5.1 that is a video effect — check the API for
the alpha/overlay effect and use it; if no such effect exists in this version, then opacity
affects the **preview and the compositor above it** only, and the export must report it as an
applied-limit rather than silently skipping. Say which of the two you built and quote the API.

### 3. Enable Layer

`ClipOption.LAYER` loses its `disabledReason`. Its control is the four moves — **raise, lower, to
front, to back** — over the clip's `trackIndex` for audio and over the layer's `zIndex` for
layers. For a video clip in a lane, "raise" and "lower" move it one lane when the target is free
and are disabled when it is not; "to front" and "to back" move it to the first or last free lane.

### 4. Enable Opacity and Fade

Both lose their reasons and gain their controls. Fade is two number fields in milliseconds, 0 to
2000, labelled "Fade in" and "Fade out" — the reference's `expression_fade` is the row label.

### 5. Animation stays disabled, with a true reason

Nothing exists for it. Its reason becomes: "Animation is not built yet: no motion preset is
implemented." Do not invent presets.

### 6. Tests

- a clip at opacity 0.5 keeps that value across a reopen
- volume 50% yields a gain effect and volume 100% yields none
- a 500 ms fade in yields a ramp whose duration is 500 ms
- Layer's raise/lower moves a clip one lane when free and is refused when the lane is occupied
- to front / to back reach the first and last lane
- Opacity and Fade have no `disabledReason`; Animation still does
- the panel renders three enabled rows where it rendered one

The bite: if the empty audio-effects list is restored, the volume and fade tests must fail.

## Gate

Commit:

```
feat(export): gain, fades and opacity reach the file, and the Layer row was never broken
```

Body: which of the four are real, which excuse was wrong, and what could not be done with a
quoted API rather than a claim.
