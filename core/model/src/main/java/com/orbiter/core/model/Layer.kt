package com.orbiter.core.model

enum class LayerKind {
    TEXT,
    STICKER,
    HANDWRITING,
    IMAGE,
}

data class LayerTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
)

data class Layer(
    val id: String,
    val clipId: String? = null,
    val kind: LayerKind,
    val transform: LayerTransform,
    val zIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val projectId: String = "",
    val text: String = "",
    val colorArgb: Int = DEFAULT_COLOR_ARGB,
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val stickerShape: String? = null,
    val contentUri: String? = null,
    /**
     * The platform family name for a text layer, or null for the default face.
     *
     * Stored as a name rather than a Typeface so the value survives a process death and
     * the database round trip; `OrbiterFonts.typeface` resolves it at draw time.
     */
    val fontFamily: String? = null,
    /**
     * The opening motion. The reference calls it layer animation and puts it beside the
     * layer's own style controls, not on a clip.
     */
    val motion: LayerMotion = LayerMotion.NONE,
    /** How long the motion takes; ignored when [motion] is NONE. */
    val motionDurationMs: Long = LayerMotion.DEFAULT_DURATION_MS,
) {
    val durationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)

    companion object {
        /** A layer may never be trimmed shorter than this, in timeline milliseconds. */
        const val MIN_DURATION_MS = 200L

        /** White, matching the default colour of the reference's text layer. */
        const val DEFAULT_COLOR_ARGB = 0xFFFFFFFF.toInt()
        const val DEFAULT_FONT_SIZE_SP = 32f
    }
}
