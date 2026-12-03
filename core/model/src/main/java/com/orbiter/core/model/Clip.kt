package com.orbiter.core.model

data class Clip(
    val id: String,
    val projectId: String,
    val trackIndex: Int,
    val startMs: Long,
    val durationMs: Long,
    val sourceUri: String,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float,
    val volumePercent: Int,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false,
    val effect: EffectSpec? = null,
    val blend: BlendMode = BlendMode.NORMAL,
    val opacity: Float = 1f,
    val transition: TransitionType? = null,
) {
    val timelineDurationMs: Long
        get() {
            val safeSpeed = speed.coerceAtLeast(MIN_SPEED)
            val trimmedSourceMs = if (trimEndMs > trimStartMs) {
                trimEndMs - trimStartMs
            } else {
                durationMs
            }
            return (trimmedSourceMs / safeSpeed).toLong().coerceAtLeast(0L)
        }

    companion object {
        const val MIN_SPEED = 0.01f

        /** A trim range may never be shorter than this, in source milliseconds. */
        const val MIN_TRIM_MS = 200L

        /** The audio sheet never asks for more than 200% or longer than five seconds. */
        const val MAX_VOLUME_PERCENT = 200
        const val MAX_FADE_MS = 5_000L
    }
}
