package com.orbiter.feature.editor

import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.TransitionType

enum class EffectsTab(val label: String) {
    EFFECT("Effect"),
    BLEND("Blend"),
    TRANSITION("Transition"),
}

data class EffectOption(
    val type: EffectType,
    val label: String,
    val shortLabel: String,
)

data class TransitionOption(
    val type: TransitionType,
    val label: String,
    /**
     * True means "falls back to Crossfade", not "is a crossfade". The exporter's
     * time-varying compositor draws every family below, so no row needs the fallback note.
     */
    val usesCrossfade: Boolean,
)

object EffectsSheetModel {

    val effects: List<EffectOption> = listOf(
        EffectOption(EffectType.BLUR_BOX, "Box Blur", "Box"),
        EffectOption(EffectType.BLUR_GAUSSIAN, "Gaussian Blur", "Gaussian"),
        EffectOption(EffectType.BLUR_MOTION, "Motion Blur", "Motion"),
        EffectOption(EffectType.BLUR_RADIAL, "Radial Blur", "Radial"),
        EffectOption(EffectType.BLUR_ZOOM, "Zoom Blur", "Zoom"),
        EffectOption(EffectType.MOSAIC_SQUARE, "Square Mosaic", "Square"),
        EffectOption(EffectType.MOSAIC_HEX, "Hexagon Mosaic", "Hexagon"),
        EffectOption(EffectType.MOSAIC_TRI, "Triangle Mosaic", "Triangle"),
    )

    /**
     * Nothing here: Media3 1.5.1's compositor can place an overlay with alpha and
     * geometry, but it processes one item at a time and never hands a shader both frames.
     * A non-NORMAL mode would therefore be another name in a list that renders nothing.
     * The enum and shader stay for a version that can supply the beneath texture; the
     * picker does not offer them until then. Opacity remains a real control.
     */
    val blends: List<BlendMode> = emptyList()

    /**
     * Every row here is drawn by the exporter's time-varying compositor. A type that was
     * only a label would have no business in this list, which is why the list was empty
     * when the compositor did not exist.
     */
    val transitions: List<TransitionOption> = listOf(
        TransitionOption(TransitionType.CROSSFADE, "Crossfade", usesCrossfade = false),
        TransitionOption(TransitionType.FADE_TO_BLACK, "Fade to Black", usesCrossfade = false),
        TransitionOption(TransitionType.SLIDE_LEFT, "Slide Left", usesCrossfade = false),
        TransitionOption(TransitionType.SLIDE_RIGHT, "Slide Right", usesCrossfade = false),
        TransitionOption(TransitionType.ZOOM_IN, "Zoom In", usesCrossfade = false),
    )
}

fun EffectType.displayName(): String = when (this) {
    EffectType.BLUR_BOX -> "Box Blur"
    EffectType.BLUR_GAUSSIAN -> "Gaussian Blur"
    EffectType.BLUR_MOTION -> "Motion Blur"
    EffectType.BLUR_RADIAL -> "Radial Blur"
    EffectType.BLUR_ZOOM -> "Zoom Blur"
    EffectType.MOSAIC_SQUARE -> "Square Mosaic"
    EffectType.MOSAIC_HEX -> "Hexagon Mosaic"
    EffectType.MOSAIC_TRI -> "Triangle Mosaic"
}

fun EffectType.shortLabel(): String = when (this) {
    EffectType.BLUR_BOX -> "Box"
    EffectType.BLUR_GAUSSIAN -> "Gaussian"
    EffectType.BLUR_MOTION -> "Motion"
    EffectType.BLUR_RADIAL -> "Radial"
    EffectType.BLUR_ZOOM -> "Zoom"
    EffectType.MOSAIC_SQUARE -> "Square"
    EffectType.MOSAIC_HEX -> "Hexagon"
    EffectType.MOSAIC_TRI -> "Triangle"
}

fun BlendMode.displayName(): String = when (this) {
    BlendMode.NORMAL -> "Normal"
    BlendMode.ADD -> "Add"
    BlendMode.AVERAGE -> "Average"
    BlendMode.COLOR_BURN -> "Color Burn"
    BlendMode.COLOR_DODGE -> "Color Dodge"
    BlendMode.DARKEN -> "Darken"
    BlendMode.DIFFERENCE -> "Difference"
    BlendMode.EXCLUSION -> "Exclusion"
    BlendMode.GLOW -> "Glow"
    BlendMode.HARD_LIGHT -> "Hard Light"
    BlendMode.HARDMIX -> "HardMix"
    BlendMode.LIGHTEN -> "Lighten"
    BlendMode.LINEAR_BURN -> "Linear Burn"
    BlendMode.LINEAR_DODGE -> "Linear Dodge"
    BlendMode.LINEAR_LIGHT -> "Linear Light"
    BlendMode.MULTIPLY -> "Multiply"
    BlendMode.NEGATION -> "Negation"
    BlendMode.OVERLAY -> "Overlay"
    BlendMode.PHOENIX -> "Phoenix"
    BlendMode.PINLIGHT -> "PinLight"
    BlendMode.REFLECT -> "Reflect"
    BlendMode.SCREEN -> "Screen"
    BlendMode.SOFT_LIGHT -> "Soft Light"
    BlendMode.SUBTRACT -> "Subtract"
    BlendMode.VIVIDLIGHT -> "VividLight"
}

fun TransitionType.displayName(): String = when (this) {
    TransitionType.CROSSFADE -> "Crossfade"
    TransitionType.FADE_TO_BLACK -> "Fade to Black"
    TransitionType.SLIDE_LEFT -> "Slide Left"
    TransitionType.SLIDE_RIGHT -> "Slide Right"
    TransitionType.ZOOM_IN -> "Zoom In"
}
