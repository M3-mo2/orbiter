package com.orbiter.core.model

import kotlin.math.roundToLong

/**
 * How many frames a layer's motion is drawn as.
 *
 * The exporter renders each layer once as a still PNG and gives the image a frame rate. A still
 * cannot move, so a motion is produced by rendering the same layer several times with the values
 * [LayerMotion.frameAt] returns and giving each image its own short duration — which is what a
 * flipbook is, and what the reference's own layer animation amounts to at this frame rate.
 *
 * 5 fps over a 3-second layer is 15 stills; the layer's rest state is one image. The count is a
 * pure function so the cost is visible in a test rather than discovered at export time.
 */
object LayerFramePlan {

    /** The rate the exporter already declares for a layer sequence. */
    const val FRAME_RATE = 5

    /**
     * The moments of the motion, in milliseconds from the layer's start.
     *
     * [motionDurationMs] is capped at the layer's length: a 200 ms layer cannot fade for 400 ms,
     * and a plan that asked for more frames than the layer lasts would produce images the
     * timeline never shows.
     */
    fun motionFrames(
        layer: Layer,
        motion: LayerMotion,
        motionDurationMs: Long = LayerMotion.DEFAULT_DURATION_MS,
    ): List<LayerFrameAt> {
        if (motion == LayerMotion.NONE) return emptyList()
        val duration = motionDurationMs.coerceIn(1L, layer.durationMs.coerceAtLeast(1L))
        val count = ((duration.toDouble() / 1_000.0) * FRAME_RATE).roundToLong()
            .coerceAtLeast(1L)
            .toInt()
        return (0 until count).map { index ->
            val progress = if (count == 1) 1f else index.toFloat() / (count - 1).toFloat()
            LayerFrameAt(
                startMs = ((index.toLong() * duration) / count),
                durationMs = ((index.toLong() + 1) * duration / count) -
                    ((index.toLong() * duration) / count),
                progress = progress,
            )
        }
    }

    /** One still of the motion, timed from the layer's start. */
    data class LayerFrameAt(
        val startMs: Long,
        val durationMs: Long,
        val progress: Float,
    )
}
