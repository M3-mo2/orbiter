package com.orbiter.core.media.gl

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.model.BlendMode

/**
 * The single blend-mode shader.
 *
 * [uTexSampler] is the layer above, [uSecondaryTexSampler] is the layer beneath. Input and
 * output are straight (non-premultiplied) RGBA. The final pixel is
 * `mix(base, blend(base, top), uOpacity)`.
 *
 * `uBlendMode` uses the stable ids from [toGlId].
 *
 * Glow and Phoenix have no universal formula. They are defined as the midpoint of the two
 * modes they sit between in [BlendMode]:
 *
 * - Glow = 0.5 * Exclusion(base, top) + 0.5 * HardLight(base, top)
 * - Phoenix = 0.5 * Overlay(base, top) + 0.5 * PinLight(base, top)
 */
@OptIn(UnstableApi::class)
class BlendShaderProgram @JvmOverloads constructor(
    private val blendMode: BlendMode,
    private val opacity: Float = 1f,
    private val secondaryTextureId: Int = -1,
) : EffectShaderProgramBase() {

    override val fragmentShaderSource: String = BLEND_FRAGMENT_SHADER_SOURCE

    override fun configureProgram(program: GlProgram) {
        program.setIntUniform("uBlendMode", blendMode.toGlId())
        program.setFloatUniform("uOpacity", opacity.coerceIn(0f, 1f))
    }

    override fun isNoOp(): Boolean =
        opacity <= 0f || (blendMode == BlendMode.NORMAL && opacity >= 1f)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val beneath = if (secondaryTextureId >= 0) secondaryTextureId else inputTexId
        drawWithProgram { program ->
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setSamplerTexIdUniform(
                "uSecondaryTexSampler",
                beneath,
                /* texUnitIndex= */ 1,
            )
        }
    }
}

/**
 * Every blend mode name appears exactly once below (in the branch comment that selects it).
 * A test asserts that invariant so a copy-paste cannot silently reuse a formula.
 */
internal const val BLEND_FRAGMENT_SHADER_SOURCE: String = """
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform sampler2D uSecondaryTexSampler;
uniform int uBlendMode;
uniform float uOpacity;
varying vec2 vTexSamplingCoord;

float colorDodge(float base, float top) {
  if (base <= 0.0) return 0.0;
  if (top >= 1.0) return 1.0;
  return min(1.0, base / (1.0 - top));
}

float colorBurn(float base, float top) {
  if (base >= 1.0) return 1.0;
  if (top <= 0.0) return 0.0;
  return 1.0 - min(1.0, (1.0 - base) / top);
}

float hardLight(float base, float top) {
  if (top <= 0.5) return 2.0 * base * top;
  return 1.0 - 2.0 * (1.0 - base) * (1.0 - top);
}

float softLight(float base, float top) {
  if (top <= 0.5) {
    return base - (1.0 - 2.0 * top) * base * (1.0 - base);
  }
  float d = base <= 0.25
      ? ((16.0 * base - 12.0) * base + 4.0) * base
      : sqrt(base);
  return base + (2.0 * top - 1.0) * (d - base);
}

float vividLight(float base, float top) {
  if (top <= 0.5) return colorBurn(base, min(1.0, 2.0 * top));
  return colorDodge(base, max(0.0, 2.0 * top - 1.0));
}

float reflectMode(float base, float top) {
  if (base >= 1.0) return 1.0;
  return min(1.0, (top * top) / (1.0 - base));
}

float pinLight(float base, float top) {
  if (top <= 0.5) return min(base, 2.0 * top);
  return max(base, 2.0 * top - 1.0);
}

vec3 hardLightVec(vec3 base, vec3 top) {
  return vec3(hardLight(base.r, top.r),
              hardLight(base.g, top.g),
              hardLight(base.b, top.b));
}

vec3 pinLightVec(vec3 base, vec3 top) {
  return vec3(pinLight(base.r, top.r),
              pinLight(base.g, top.g),
              pinLight(base.b, top.b));
}

vec3 blend(vec3 base, vec3 top) {
  if (uBlendMode == 0) { // NORMAL
    return top;
  } else if (uBlendMode == 1) { // ADD
    return min(vec3(1.0), base + top);
  } else if (uBlendMode == 2) { // AVERAGE
    return (base + top) * 0.5;
  } else if (uBlendMode == 3) { // COLOR_BURN
    return vec3(colorBurn(base.r, top.r),
                colorBurn(base.g, top.g),
                colorBurn(base.b, top.b));
  } else if (uBlendMode == 4) { // COLOR_DODGE
    return vec3(colorDodge(base.r, top.r),
                colorDodge(base.g, top.g),
                colorDodge(base.b, top.b));
  } else if (uBlendMode == 5) { // DARKEN
    return min(base, top);
  } else if (uBlendMode == 6) { // DIFFERENCE
    return abs(base - top);
  } else if (uBlendMode == 7) { // EXCLUSION
    return base + top - 2.0 * base * top;
  } else if (uBlendMode == 8) { // GLOW
    return 0.5 * (base + top - 2.0 * base * top) + 0.5 * hardLightVec(base, top);
  } else if (uBlendMode == 9) { // HARD_LIGHT
    return hardLightVec(base, top);
  } else if (uBlendMode == 10) { // HARDMIX
    return vec3(base.r + top.r >= 1.0 ? 1.0 : 0.0,
                base.g + top.g >= 1.0 ? 1.0 : 0.0,
                base.b + top.b >= 1.0 ? 1.0 : 0.0);
  } else if (uBlendMode == 11) { // LIGHTEN
    return max(base, top);
  } else if (uBlendMode == 12) { // LINEAR_BURN
    return max(vec3(0.0), base + top - 1.0);
  } else if (uBlendMode == 13) { // LINEAR_DODGE
    return min(vec3(1.0), base + top);
  } else if (uBlendMode == 14) { // LINEAR_LIGHT
    return clamp(base + 2.0 * top - 1.0, 0.0, 1.0);
  } else if (uBlendMode == 15) { // MULTIPLY
    return base * top;
  } else if (uBlendMode == 16) { // NEGATION
    return 1.0 - abs(1.0 - base - top);
  } else if (uBlendMode == 17) { // OVERLAY
    return hardLightVec(top, base);
  } else if (uBlendMode == 18) { // PHOENIX
    return 0.5 * hardLightVec(top, base) + 0.5 * pinLightVec(base, top);
  } else if (uBlendMode == 19) { // PINLIGHT
    return pinLightVec(base, top);
  } else if (uBlendMode == 20) { // REFLECT
    return vec3(reflectMode(base.r, top.r),
                reflectMode(base.g, top.g),
                reflectMode(base.b, top.b));
  } else if (uBlendMode == 21) { // SCREEN
    return base + top - base * top;
  } else if (uBlendMode == 22) { // SOFT_LIGHT
    return vec3(softLight(base.r, top.r),
                softLight(base.g, top.g),
                softLight(base.b, top.b));
  } else if (uBlendMode == 23) { // SUBTRACT
    return max(vec3(0.0), base - top);
  } else if (uBlendMode == 24) { // VIVIDLIGHT
    return vec3(vividLight(base.r, top.r),
                vividLight(base.g, top.g),
                vividLight(base.b, top.b));
  }
  return top;
}

void main() {
  vec4 baseColor = texture2D(uSecondaryTexSampler, vTexSamplingCoord);
  vec4 topColor = texture2D(uTexSampler, vTexSamplingCoord);
  float opacity = clamp(uOpacity, 0.0, 1.0);
  vec3 blended = blend(baseColor.rgb, topColor.rgb);
  gl_FragColor = vec4(
      mix(baseColor.rgb, blended, opacity),
      mix(baseColor.a, topColor.a, opacity));
}
"""
