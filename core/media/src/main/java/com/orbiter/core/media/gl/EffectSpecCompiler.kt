package com.orbiter.core.media.gl

import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType

private const val MAX_BLUR_RADIUS_PX = 24f
private const val MIN_MOSAIC_CELL_PX = 2f
private const val MAX_MOSAIC_CELL_PX = 64f

/**
 * Turns a model [EffectSpec] into a Media3 [Effect], or null when it is the identity.
 *
 * Intensity is normalised to 0..1. Zero intensity is the identity and compiles to null; any
 * positive intensity maps into a bounded, device-friendly parameter range.
 */
@OptIn(UnstableApi::class)
fun compile(spec: EffectSpec): Effect? {
    val strength = spec.intensity.coerceIn(0f, 1f)
    if (strength <= 0f) return null

    return when (spec.type) {
        EffectType.BLUR_BOX ->
            BlurProgram(BlurKind.BOX, strength * MAX_BLUR_RADIUS_PX)
        EffectType.BLUR_GAUSSIAN ->
            BlurProgram(BlurKind.GAUSSIAN, strength * MAX_BLUR_RADIUS_PX)
        EffectType.BLUR_MOTION ->
            BlurProgram(BlurKind.MOTION, strength * MAX_BLUR_RADIUS_PX)
        EffectType.BLUR_RADIAL ->
            BlurProgram(BlurKind.RADIAL, strength * MAX_BLUR_RADIUS_PX)
        EffectType.BLUR_ZOOM ->
            BlurProgram(BlurKind.ZOOM, strength * MAX_BLUR_RADIUS_PX)
        EffectType.MOSAIC_SQUARE ->
            MosaicProgram(MosaicKind.SQUARE, mosaicCell(strength))
        EffectType.MOSAIC_HEX ->
            MosaicProgram(MosaicKind.HEXAGON, mosaicCell(strength))
        EffectType.MOSAIC_TRI ->
            MosaicProgram(MosaicKind.TRIANGLE, mosaicCell(strength))
    }
}

private fun mosaicCell(strength: Float): Float =
    MIN_MOSAIC_CELL_PX + strength * (MAX_MOSAIC_CELL_PX - MIN_MOSAIC_CELL_PX)
