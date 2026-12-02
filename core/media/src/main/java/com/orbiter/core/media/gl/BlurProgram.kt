package com.orbiter.core.media.gl

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.UnstableApi

enum class BlurKind(internal val glId: Int) {
    BOX(0),
    GAUSSIAN(1),
    MOTION(2),
    RADIAL(3),
    ZOOM(4),
}

/**
 * Blur family. [radiusPx] is in source-image pixels. The kernel is always bounded to nine
 * taps so a phone GPU can run it per frame.
 *
 * - Box uses a 3x3 grid of equal weights.
 * - Gaussian uses a 3x3 separable grid (1:2:1 in each axis).
 * - Motion samples nine points along [angleRadians].
 * - Radial samples nine points along the vector from the image centre.
 * - Zoom samples nine scaled copies of the coordinate toward the centre.
 */
@OptIn(UnstableApi::class)
class BlurProgram(
    private val kind: BlurKind,
    private val radiusPx: Float,
) : EffectShaderProgramBase() {

    var angleRadians: Float = 0f

    override val fragmentShaderSource: String = BLUR_FRAGMENT_SHADER_SOURCE

    override fun isNoOp(): Boolean = radiusPx <= 0f

    override fun configureProgram(program: GlProgram) {
        program.setIntUniform("uBlurKind", kind.glId)
        program.setFloatUniform("uRadiusPx", radiusPx.coerceAtLeast(0f))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val width = frameWidth.coerceAtLeast(1).toFloat()
        val height = frameHeight.coerceAtLeast(1).toFloat()
        drawWithProgram { program ->
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setFloatsUniform("uTexelSize", floatArrayOf(1f / width, 1f / height))
            program.setFloatsUniform("uCenter", floatArrayOf(0.5f, 0.5f))
            program.setFloatUniform("uAngle", angleRadians)
        }
    }
}

internal const val BLUR_FRAGMENT_SHADER_SOURCE: String = """
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform int uBlurKind;
uniform float uRadiusPx;
uniform vec2 uTexelSize;
uniform vec2 uCenter;
uniform float uAngle;
varying vec2 vTexSamplingCoord;

void main() {
  vec2 uv = vTexSamplingCoord;
  vec4 sum = vec4(0.0);
  float sumWeight = 0.0;

  if (uBlurKind == 0) {
    // Box: equal weights over a 3x3 grid (nine taps total).
    float stepPx = max(1.0, uRadiusPx * 0.5);
    for (int y = -1; y <= 1; y++) {
      for (int x = -1; x <= 1; x++) {
        vec2 offset = vec2(float(x), float(y)) * uTexelSize * stepPx;
        sum += texture2D(uTexSampler, uv + offset);
        sumWeight += 1.0;
      }
    }
  } else if (uBlurKind == 1) {
    // Gaussian: separable 1:2:1 weights over the same 3x3 grid (nine taps total).
    float stepPx = max(1.0, uRadiusPx * 0.5);
    for (int y = -1; y <= 1; y++) {
      for (int x = -1; x <= 1; x++) {
        float wx = x == 0 ? 2.0 : 1.0;
        float wy = y == 0 ? 2.0 : 1.0;
        float weight = wx * wy;
        vec2 offset = vec2(float(x), float(y)) * uTexelSize * stepPx;
        sum += texture2D(uTexSampler, uv + offset) * weight;
        sumWeight += weight;
      }
    }
  } else if (uBlurKind == 2) {
    // Motion: a nine-tap line kernel along uAngle.
    vec2 direction = vec2(cos(uAngle), sin(uAngle));
    for (int i = 0; i < 9; i++) {
      float t = float(i - 4) / 4.0;
      float weight = exp(-2.0 * t * t);
      vec2 offset = direction * t * uRadiusPx * uTexelSize;
      sum += texture2D(uTexSampler, uv + offset) * weight;
      sumWeight += weight;
    }
  } else if (uBlurKind == 3) {
    // Radial: a nine-tap kernel along the vector from the centre.
    vec2 direction = uv - uCenter;
    float lengthFromCenter = length(direction);
    direction = lengthFromCenter > 0.0001 ? direction / lengthFromCenter : vec2(0.0);
    for (int i = 0; i < 9; i++) {
      float t = float(i - 4) / 4.0;
      float weight = exp(-2.0 * t * t);
      vec2 offset = direction * t * uRadiusPx * uTexelSize;
      sum += texture2D(uTexSampler, uv + offset) * weight;
      sumWeight += weight;
    }
  } else {
    // Zoom: nine copies of the coordinate scaled toward the centre.
    for (int i = 0; i < 9; i++) {
      float t = float(i - 4) / 4.0;
      float weight = exp(-2.0 * t * t);
      float scale = 1.0 + t * uRadiusPx * 0.01;
      vec2 sampleUv = uCenter + (uv - uCenter) * scale;
      sum += texture2D(uTexSampler, sampleUv) * weight;
      sumWeight += weight;
    }
  }

  gl_FragColor = sumWeight > 0.0 ? sum / sumWeight : texture2D(uTexSampler, uv);
}
"""
