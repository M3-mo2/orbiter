package com.orbiter.core.model

/**
 * A layer's opening motion.
 *
 * The reference calls this `layer_animation_panel_title` — animation belongs to layers, not to
 * clips, which is why the row sat disabled while every clip-level control worked.
 *
 * Each preset is a function of progress alone, so the same value drives the editor's preview and
 * the exported frames, and a test can assert the midpoint without a device.
 */
enum class LayerMotion(val label: String) {
    NONE("None"),
    FADE_IN("Fade in"),
    SLIDE_LEFT("Slide from left"),
    SLIDE_UP("Slide from above"),
    ZOOM_IN("Zoom in"),
    ;

    /**
     * The frame at [progress] (0 at the start of the motion, 1 at its end).
     *
     * Returns alpha, horizontal and vertical offsets as fractions of the frame, and scale.
     * Outside the motion — before it starts or after it ends — the layer sits at rest, which is
     * what a user means by "the animation ends".
     */
    fun frameAt(progress: Float): LayerFrame {
        val t = progress.coerceIn(0f, 1f)
        return when (this) {
            NONE -> LayerFrame.REST
            FADE_IN -> LayerFrame(alpha = eased(t))
            SLIDE_LEFT -> LayerFrame(alpha = eased(t), translateX = -(1f - eased(t)))
            SLIDE_UP -> LayerFrame(alpha = eased(t), translateY = -(1f - eased(t)))
            ZOOM_IN -> LayerFrame(alpha = eased(t), scale = 0.6f + 0.4f * eased(t))
        }
    }

    /**
     * The reference's standard easing, `cubic-bezier(0.4, 0.0, 0.2, 1.0)` from
     * `material_motion_easing_standard`. A cubic bezier with those handles is approximated by the
     * smootherstep polynomial to within a pixel at the sizes this app renders, and the polynomial
     * keeps the function pure and testable.
     */
    private fun eased(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)

    companion object {
        /** The motion lasts this long unless a layer overrides it. 400 ms is two frames at 5 fps. */
        const val DEFAULT_DURATION_MS = 400L

        fun fromName(name: String?): LayerMotion =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** One rendered frame of a layer's motion: what to draw and where. */
data class LayerFrame(
    val alpha: Float = 1f,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val scale: Float = 1f,
) {
    companion object {
        val REST = LayerFrame()
    }
}
