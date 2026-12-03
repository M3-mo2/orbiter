Add the **Color** and **Adjustment** options the reference puts on a clip.

From the reference's `adjustment_*` strings — these are its exact controls:

```
Brightness · Contrast · Saturation · Hue · Temperature
Highlights · Shadows · Vibrance · Gamma · Gain · Lift
```

and a note it shows: *"The settings will be applied to all clips"* — the reference offers to
broadcast an adjustment to every clip on the timeline. Include that.

**Do not run Gradle.** Do not inspect dependency jars. Write, commit, finish.

## Deliver

### 1. Model

`Clip` gains `adjustment: ClipAdjustment?` where

```kotlin
data class ClipAdjustment(
    val brightness: Float = 0f,   // -1..1
    val contrast: Float = 0f,     // -1..1
    val saturation: Float = 0f,   // -1..1
    val hue: Float = 0f,          // -180..180 degrees
    val temperature: Float = 0f,  // -1 (cool) .. 1 (warm)
    val highlights: Float = 0f,   // -1..1
    val shadows: Float = 0f,      // -1..1
    val vibrance: Float = 0f,     // -1..1
) {
    val isIdentity: Boolean get() = ...
}
```

`gamma`, `gain` and `lift` are for advanced grading and may stay out of the sheet; note that in
the body rather than pretending they exist.

Room entity, mapper, migration, exported schema, no destructive fallback.

### 2. `:core:media` — the shader

`AdjustmentShaderProgram : GlShaderProgram` with one pass and these uniforms:

```glsl
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform float uBrightness;   // additive, scaled by 0.35
uniform float uContrast;     // pivot 0.5, factor 1 + value
uniform float uSaturation;   // luminance luma 0.299/0.587/0.114
uniform float uHue;          // degrees, rotate in YIQ
uniform float uTemperature;  // warm adds red, removes blue
uniform float uHighlights;   // curve above 0.5
uniform float uShadows;      // curve below 0.5
uniform float uVibrance;     // saturation weighted by (1 - saturation)
varying vec2 vTexSamplingCoord;
```

Apply in this order and say why in a comment: white balance → exposure → contrast → hue →
saturation → vibrance → highlights/shadows. `isNoOp` returns `adjustment.isIdentity`.

### 3. The sheet

Two columns in the options panel, in the reference's order:

- **Color** — a row of preset tints (warm, cool, sepia, mono, vivid) as swatches; tapping one
  writes an adjustment, and a **None** chip clears it.
- **Adjustment** — eight sliders in the reference's order with their exact labels, each
  showing its value, and a **Reset** button.

Plus the reference's broadcast: after changing a slider, a compact row appears —
*"Apply to all clips"* with an Apply action. It copies this clip's adjustment to every clip on
the video track as one undo step.

### 4. Timeline badge

A clip with a non-identity adjustment draws a small dot in `TimelineTokens.effectLayer` next
to its existing badges, so an adjusted clip is visible without opening anything.

### 5. Tests

- an identity adjustment yields `isNoOp` and no effect in the chain
- brightness −1 and +1 clamp the output rather than wrap
- applying to all copies to every video clip and is one undo step
- the model round-trips through Room with the new field
- each slider's label matches the reference's string exactly (a table-driven test)

## Gate

Commit:

```
feat(color): the reference's colour presets and eight adjustments
```

Body: the shader's order and why, which of the reference's eleven controls were left out, and
whether "apply to all" is one undo entry.
