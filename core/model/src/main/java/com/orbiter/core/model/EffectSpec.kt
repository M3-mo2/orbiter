package com.orbiter.core.model

enum class EffectType {
    BLUR_BOX,
    BLUR_GAUSSIAN,
    BLUR_MOTION,
    BLUR_RADIAL,
    BLUR_ZOOM,
    MOSAIC_SQUARE,
    MOSAIC_HEX,
    MOSAIC_TRI,
}

data class EffectSpec(
    val type: EffectType,
    val intensity: Float = 1f,
)
