Implement the **GL shader layer** for effects and blending.

You are working in a **separate git worktree** (`orbiter-gl`) so a parallel agent can work in
the main tree. Therefore:

- **You own `core/media/` and nothing else.** Every file you create or edit must live under
  `core/media/`.
- **Do NOT touch** `feature/editor/`, `core/ui/`, `core/model/`, `core/domain/`,
  `core/data/`, `app/`, `settings.gradle.kts`, `gradle/libs.versions.toml`, or any
  `AndroidManifest.xml`. A parallel agent is editing those right now, and your branch will be
  merged into theirs.
- If you believe a change outside `core/media/` is required (for example a new dependency),
  **do not make it** — write it in your final message under a `NEEDED ELSEWHERE:` heading and
  leave the code compiling without it.

**Do not run Gradle here.** GitHub Actions is the build, and memory is tight.

## What exists already

`:core:model` has `BlendMode` (25 entries) and `EffectSpec`. Read them first — this module
consumes those types. If a type you need is missing, define it **inside `core/media`** rather
than editing `:core:model`.

## Deliver, all under `core/media/src/main/java/com/orbiter/core/media/gl/`

### 1. `BlendModeGlsl.kt`

```kotlin
/** Maps the model's BlendMode onto the uniform integer the shader switches on. */
internal fun BlendMode.toGlId(): Int
```

The ids must be **stable** — document them as a contract, because the shader hardcodes them.

### 2. `BlendShaderProgram.kt`

One `androidx.media3.effect.GlShaderProgram` subclass with a `uniform int uBlendMode` switch.
Not 25 classes.

```glsl
#version 100
precision mediump float;
uniform sampler2D uTexSampler;          // the layer above
uniform sampler2D uSecondaryTexSampler; // the layer beneath
uniform int   uBlendMode;
uniform float uOpacity;
varying vec2 vTexSamplingCoord;
```

Implement all 25 modes. Standard separable formulas for Normal, Multiply, Screen, Overlay,
Darken, Lighten, ColorDodge, ColorBurn, HardLight, SoftLight, Difference, Exclusion,
LinearBurn, LinearDodge, VividLight, LinearLight, PinLight, HardMix, Reflect, Negation,
Average, Subtract, Add. For **Glow** and **Phoenix** there is no universal formula — derive
them from the pair they sit beside and state the formula in a comment and in your final
message.

Pixel result: `mix(base, blend(base, top), uOpacity)`.

### 3. `BlurProgram.kt`

```kotlin
enum class BlurKind { BOX, GAUSSIAN, MOTION, RADIAL, ZOOM }
class BlurProgram(private val kind: BlurKind, private val radiusPx: Float) : GlShaderProgram()
```

- Gaussian: 9-tap separable kernel
- Box: equal weights
- Motion: a line kernel along `uAngle`
- Radial: kernel along the vector from centre
- Zoom: kernel sampled by scaling the coordinate toward centre
- `isNoOp` returns true when `radiusPx <= 0`

Keep the kernel loop bounded (max 9 taps) — a phone GPU will not survive more.

### 4. `MosaicProgram.kt`

```kotlin
enum class MosaicKind { SQUARE, HEXAGON, TRIANGLE }
class MosaicProgram(private val kind: MosaicKind, private val cellPx: Float) : GlShaderProgram()
```

Square is exact. Hexagon and triangle are cell-geometry approximations — implement them and
say in a comment how you approximated each.

### 5. `EffectSpecCompiler.kt`

```kotlin
/** Turns a model EffectSpec into a Media3 Effect, or null when it is the identity. */
fun compile(spec: EffectSpec): androidx.media3.common.Effect?
```

This is the only public entry point the editor will call.

### 6. Tests — `core/media/src/test/java/.../gl/`

Plain JVM unit tests, no GL context available, so test what can be tested without one:

- `BlendMode.toGlId()` is a **bijection** over all 25 entries: no duplicates, no gaps
- `compile(spec)` returns null for the identity spec
- `compile(spec)` returns a `BlurProgram` for each blur kind and a `MosaicProgram` for each
  mosaic kind
- `isNoOp` is true at zero strength for every effect kind, false above it

Write the GLSL as string constants in Kotlin so a test can assert every mode name appears in
the shader source exactly once — that catches a copy-paste that silently reuses one formula.

### 7. `core/media/README.md`

The uniform contract: the id table, the two texture slots, and the one line that says the
shader expects premultiplied alpha or not.

## Gate

Code reads correctly: every import resolves against Media3 1.5.1 and Kotlin 2.0.21. Then
commit **only your files**:

```
feat(media): the GL shader layer — 25 blend modes, blur and mosaic
git add core/media
```

Do not `git add -A` — that would sweep the other agent's work in this worktree's sibling.

Finish with a `NEEDED ELSEWHERE:` section if you needed anything outside your fence.
