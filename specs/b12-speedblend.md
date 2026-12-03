Make speed and blend do what their controls claim.

**Do not run Gradle.** Own `core/media`. Do not touch `feature/editor` — a parallel run may be in
that directory.

## What a grep says

The two functions that produce what the user sees and gets are `TimelinePlaylistFactory`
(the preview) and `ProjectExporter` (the file). Counting a symbol in `ProjectExporter.kt`:

| model field | in the exporter | in the player factory |
|---|---|---|
| `effect` | 8 | — |
| `opacity` | 3 | — |
| `volumePercent` | 2 | — |
| `fadeInMs` / `fadeOutMs` | 2 each | — |
| **`speed`** | **0** | **0** |
| **`blend`** | **0** | **0** |

`speed` is read only by `PreviewChrome` (a label) and `TimelineCanvas` (clip width). `blend` has a
full GLSL implementation in `core/media/gl/BlendShaderProgram.kt` and a `PreviewEffects.kt` that
uses it — and neither the playlist nor the exporter calls either.

So: a clip set to 2× plays at 1× and exports at 1×; twenty-five blend modes render nothing. Both
have controls, state, undo and tests.

## Task one: speed

A clip's `speed` must change how long it occupies the timeline when it plays and when it is
exported. `EditedMediaItem` carries a `speed` — check the 1.5.1 API for the field on
`MediaItem.Builder` or on the `EditedMediaItem`'s effects, pick the one that exists, and use it.

- preview: the player factory applies the same factor, so the phone and the file agree
- export: one test asserts the sequence's item reports the clip's speed
- a clip at 2× with a 4 s source occupies 2 s; assert that against the timeline duration the
  model already computes, so the three places that reason about duration cannot drift

If 1.5.1 has no speed control on an edited item, say so with the API you inspected and stop —
do not set the field in the model and call it done.

## Task two: blend

Twenty-five `BlendMode`s have a shader implementation and no consumer. Decide honestly between two
outcomes and state which you built:

**A.** Wire the preview: `PreviewEffects` already produces a GL pipeline; if the player factory can
attach it per item, do that, and a test asserts that a clip with a non-NORMAL blend produces a
different pipeline than one with NORMAL.

**B.** If compositing two clips with a blend mode cannot be done in media3 1.5.1 because a blend
needs both frames at once and the API composites one item at a time, then the blend modes cannot
work at all in this version. In that case **remove them from the picker or label them as preview
only with the reason**, because a picker of twenty-five modes that renders nothing is the exact
defect this project keeps finding. Do not leave them as they are.

Either way the `EffectsSheet` must not offer a mode that does nothing silently.

## Tests

- a clip at 2× has a timeline duration half its source, and the sequence item carries 2×
- a clip at 0.5× has double
- speed survives the round trip through the database
- the blend test per the outcome you chose
- whichever outcome, the sheet and the implementation agree: enumerate the modes the sheet offers
  and assert each one is handled by the code path

The bite: if the speed field is removed from the edited item, the duration tests must fail.

## Gate

Commit:

```
fix(media): speed reaches the player and the file, and blends stop being a list of names
```

Body: which media3 API carries speed, and which of A or B you built for blend with the reason.
