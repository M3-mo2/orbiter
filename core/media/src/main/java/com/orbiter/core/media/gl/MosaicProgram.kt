package com.orbiter.core.media.gl

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.UnstableApi

enum class MosaicKind(internal val glId: Int) {
    SQUARE(0),
    HEXAGON(1),
    TRIANGLE(2),
}

/**
 * Mosaic family with a square-cell size of [cellPx] source pixels.
 *
 * Square is exact: the coordinate is quantised to the centre of its cell.
 *
 * Hexagon is an approximation: cells are laid out as an offset-row lattice (every other row
 * is shifted half a cell) and each cell is sampled at its centre. A true hexagon distance
 * field would need more than a single cheap segment.
 *
 * Triangle is an approximation: the x axis is skewed by half a cell per row so the square
 * lattice reads as a triangular lattice, then each cell is sampled at its centre.
 */
@OptIn(UnstableApi::class)
class MosaicProgram(
    private val kind: MosaicKind,
    private val cellPx: Float,
) : EffectShaderProgramBase() {

    override val fragmentShaderSource: String = MOSAIC_FRAGMENT_SHADER_SOURCE

    override fun isNoOp(): Boolean = cellPx <= 0f

    override fun configureProgram(program: GlProgram) {
        program.setIntUniform("uMosaicKind", kind.glId)
        program.setFloatUniform("uCellPx", cellPx.coerceAtLeast(1f))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val width = frameWidth.coerceAtLeast(1).toFloat()
        val height = frameHeight.coerceAtLeast(1).toFloat()
        drawWithProgram { program ->
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setFloatsUniform("uTexelSize", floatArrayOf(1f / width, 1f / height))
        }
    }
}

internal const val MOSAIC_FRAGMENT_SHADER_SOURCE: String = """
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform int uMosaicKind;
uniform float uCellPx;
uniform vec2 uTexelSize;
varying vec2 vTexSamplingCoord;

void main() {
  vec2 uv = vTexSamplingCoord;
  vec2 cell = max(vec2(1.0), vec2(uCellPx, uCellPx) * uTexelSize);
  vec2 sampleUv = uv;

  if (uMosaicKind == 0) {
    // Square: exact cell quantisation.
    vec2 id = floor(uv / cell);
    sampleUv = (id + 0.5) * cell;
  } else if (uMosaicKind == 1) {
    // Hexagon approximation: offset-row lattice sampled at each cell centre.
    float row = floor(uv.y / cell.y);
    float rowOffset = mod(row, 2.0) * 0.5;
    vec2 id = floor(vec2(uv.x / cell.x - rowOffset, uv.y / cell.y));
    sampleUv = vec2(
        (id.x + 0.5 + rowOffset) * cell.x,
        (id.y + 0.5) * cell.y);
  } else {
    // Triangle approximation: skew x by half a cell per row.
    float row = floor(uv.y / cell.y);
    float skew = row * 0.5;
    vec2 id = floor(vec2(uv.x / cell.x - skew, uv.y / cell.y));
    sampleUv = vec2(
        (id.x + 0.5 + skew) * cell.x,
        (id.y + 0.5) * cell.y);
  }

  gl_FragColor = texture2D(uTexSampler, sampleUv);
}
"""
