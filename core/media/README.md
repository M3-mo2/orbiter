# `:core:media`

Media3 wrappers for the ORBITER renderer. The GL shader layer lives in
`com.orbiter.core.media.gl`.

## Blend shader uniform contract

`BlendShaderProgram` is one Media3 `GlShaderProgram` with a `uniform int uBlendMode`
switch. The integer ids are a stable ABI with the shader: never renumber or reuse them.

| id | mode | id | mode | id | mode |
|----|------|----|------|----|------|
| 0 | `NORMAL` | 9 | `HARD_LIGHT` | 18 | `PHOENIX` |
| 1 | `ADD` | 10 | `HARDMIX` | 19 | `PINLIGHT` |
| 2 | `AVERAGE` | 11 | `LIGHTEN` | 20 | `REFLECT` |
| 3 | `COLOR_BURN` | 12 | `LINEAR_BURN` | 21 | `SCREEN` |
| 4 | `COLOR_DODGE` | 13 | `LINEAR_DODGE` | 22 | `SOFT_LIGHT` |
| 5 | `DARKEN` | 14 | `LINEAR_LIGHT` | 23 | `SUBTRACT` |
| 6 | `DIFFERENCE` | 15 | `MULTIPLY` | 24 | `VIVIDLIGHT` |
| 7 | `EXCLUSION` | 16 | `NEGATION` | | |
| 8 | `GLOW` | 17 | `OVERLAY` | | |

Texture slots:

- `uTexSampler` — unit 0, the layer **above** (the top/source layer).
- `uSecondaryTexSampler` — unit 1, the layer **beneath** (the base/destination layer).
- `uOpacity` — 0..1; the pixel is `mix(base, blend(base, top), uOpacity)`.

The blend shader expects **straight (non-premultiplied) RGBA** on both samplers and writes
straight RGBA. That matches Media3's own effect shaders, which keep RGB and alpha separate.

Glow and Phoenix have no universal formula. They are defined as the midpoint of the two
modes they sit between in `BlendMode`:

- `GLOW = 0.5 * EXCLUSION + 0.5 * HARD_LIGHT`
- `PHOENIX = 0.5 * OVERLAY + 0.5 * PINLIGHT`

## Blur and mosaic

`BlurProgram` covers `BOX`, `GAUSSIAN`, `MOTION`, `RADIAL` and `ZOOM`, all with a bounded
nine-tap kernel. `MosaicProgram` covers `SQUARE` (exact cell quantisation), `HEXAGON`
(offset-row cell approximation) and `TRIANGLE` (skewed triangular-lattice approximation).

`compile(EffectSpec)` is the editor's entry point. It returns `null` for the identity
(zero intensity) and a `BlurProgram` / `MosaicProgram` otherwise.

## Verification

The JVM unit tests under `src/test` check the blend-id bijection, the shader's
one-name-per-formula invariant, the identity mapping, effect class selection and `isNoOp`.
Rendering itself needs a GL context/device and is **UNVERIFIED** here; CI builds the APK.
