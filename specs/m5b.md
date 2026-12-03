Wire the effect layer into the editor UI.

`:core:media/gl` already holds the whole shader layer — 25 blend modes, five blur kinds,
three mosaic kinds, and `EffectSpecCompiler.compile(spec)`. `:core:model` holds `BlendMode`
and `EffectSpec`. **Read both first; change neither.** Your job is the UI and the wiring.

**Do not run Gradle anywhere.** The parent builds. Write code that compiles on the first
attempt: every import resolves, every symbol exists in the version pinned.

## Deliver

### 1. Effect state on the clip

`EffectSpec` and `BlendMode` may not yet be stored on `Clip`. If they are not, add them to
`Clip` with defaults (`effect = null`, `blend = BlendMode.NORMAL`, `opacity = 1f`) and
update the Room entity, its mapper, and the `clip` table. A schema change means bumping the
database version and adding a migration — write the migration, do not use
`fallbackToDestructiveMigration`.

### 2. The effects sheet

In `feature/editor`, a bottom sheet opened by the existing `Effects` and `Transition` tool
buttons. Three tabs:

- **Effect** — the eight from `docs/analysis/strings.md`: Box blur, Gaussian blur, Motion
  blur, Radial blur, Zoom blur, Square mosaic, Hexagon mosaic, Triangle mosaic. One slider:
  intensity 0–100. Selecting one applies it to the selected clip.
- **Blend** — the 25 modes plus an opacity slider 0–100. Applies to the selected clip.
- **Transition** — Crossfade, Fade to Black, Slide Left, Slide Right, Zoom In. Applies to
  the boundary between the selected clip and the next one. Crossfade and Fade to Black are
  real; the other three fall back to crossfade and **the UI must say so** on those rows.

Every change goes through `EditorEvent` and lands in the undo history as one entry per
gesture, like a trim does.

### 3. Show it on the timeline

A clip with an effect draws a small badge with the effect's short name in its corner, using
`TimelineTokens.effectLayer` for the colour. A clip with a non-normal blend draws a badge in
the same place with the blend's name. Draw these inside `TimelineCanvas` in the existing
draw order, after the clip body and before the trim handles.

### 4. Apply it to the preview

The preview player is a plain `ExoPlayer` fed by `TimelinePlaylistFactory`. Effects cannot
be applied by ExoPlayer. So:

- `EffectSpecCompiler.compile` returns a Media3 `Effect`; attach it with
  `MediaItem.Builder().setEffects(listOf(effect))` for items whose clip carries one
- if the pinned Media3 version does not accept an effect on a `MediaItem` fed to
  `ExoPlayer`, say so in your final message under `NEEDS DECISION:` and leave the wiring
  calling a single function `applyPreviewEffects(item, clip)` so the swap is one place
- **never** call `CompositionPlayer` — it is experimental, it crashed on device, and it was
  removed from this project on purpose

### 5. Tests

In `feature/editor/src/test`, plain JVM tests:

- a clip with no effect yields an item with no effects
- every `BlendMode` value maps through `toGlId()` without throwing
- the sheet's model lists exactly eight effects and 25 blends
- applying an effect then undoing restores the previous clip state

## Gate

Commit only your files:

```
feat(effects): the effects sheet, timeline badges, and preview wiring
```

In the body: whether effects reached the preview player, and what `NEEDS DECISION:` items
are open.
