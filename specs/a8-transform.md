Add the clip transform options the reference puts on a selected clip.

The reference's own option list for a selected clip, from its `help_option_*` strings:

```
Clip Effects · Color · Adjustment · Filter · Cropping · Rotate / Mirroring
Speed · Trim Split · Volume envelope · Volume · Capture
```

and its transform vocabulary: `action_reverse_clip = "Duplicate and reverse"`,
`option_reverse = "Reverse"`, `help_option_rotate = "Rotate / Mirroring"`,
`img_crop_fill = "Fill screen"`, `img_crop_none = "Fit in screen"`,
`kedl_trans_3dflip = "3D Flip"`.

We have Effect, Transition, Speed and Mix in the options panel. **Rotate, mirror, crop and
reverse are missing entirely.**

**Do not run Gradle.** Do not inspect dependency jars. Write, commit, finish.

## Deliver

### 1. Model

`Clip` gains:

- `rotationQuarterTurns: Int = 0` — 0..3, clockwise
- `flipHorizontal: Boolean = false`
- `flipVertical: Boolean = false`
- `cropLeft/Right/Top/Bottom: Float = 0f` — fractions 0..0.45 each
- `isReversed: Boolean = false`

Room entity, mapper, migration to the next version, exported schema. No destructive fallback.

### 2. `:core:media` — the effect

```kotlin
object TransformEffects {
    /** A single Media3 effect chain for a clip's rotation, mirror and crop. */
    fun forClip(clip: Clip): List<Effect>
}
```

Use Media3's documented 1.5.1 effects: `Presentation.createForWidthAndHeight` for the output
frame and a custom `GlShaderProgram` for the mirror plus the UV crop. Rotation is a multiple of
90°, so implement it by swapping the sampling coordinates in the same shader rather than by
composing several effects — one pass, no intermediate buffers.

The shader:

```glsl
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform int   uQuarterTurns;   // 0..3 clockwise
uniform vec2  uFlip;           // (1,1) normal, (-1,1) horizontal, (1,-1) vertical
uniform vec4  uCrop;           // left, top, right, bottom inset as fractions
varying vec2 vTexSamplingCoord;
```

`isNoOp` returns true when turns are 0, both flips are false and the crop is all zeros.

### 3. Options panel

Add three columns to the selected clip's options, in the reference's order — **Rotate /
Mirroring**, **Cropping**, **Speed** (already there) — where:

- **Rotate / Mirroring**: four buttons — rotate left 90°, rotate right 90°, mirror horizontal,
  mirror vertical. Each is one undo step. A small readout says `90°` or `Mirrored`.
- **Cropping**: four sliders (left, right, top, bottom) 0–45%, and a **Reset** button. The
  preview crops live.
- **Reverse**: a toggle that duplicates the clip and reverses it — the reference's
  *Duplicate and reverse*. Reversing a source is not something `ExoPlayer` can do, so this
  writes a reversed copy with `Transformer` and swaps the clip's uri. If that is too much for
  one pass, place a button that says it needs a transcode and wire the model flag, and say so
  in the body.

### 4. The timeline shows it

A rotated clip's timeline block draws a small `90°` badge; a mirrored one draws a `⇄`; a
reversed one draws `◀`. Do not let the badges collide with the effect badge — stack them from
the right edge.

### 5. Tests

- a clip with no transform yields `isNoOp` effects or none at all
- four quarter turns equal no rotation
- cropping 45% on both sides clamps to 10% usable width rather than inverting
- each rotate press is one undo entry and undo restores the previous turn count
- the model round-trips through Room with all five new fields

## Gate

Commit:

```
feat(transform): clip rotation, mirroring, cropping and reverse
```

Body: the shader's uniform contract, and whether reverse transcodes or only flags.
