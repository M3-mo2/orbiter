package com.orbiter.core.media

import com.orbiter.core.model.Clip
import kotlin.math.min

/**
 * Audio carried alongside a playlist item so playback can apply the clip's gain without
 * looking the clip up in the editor state on every frame.
 */
data class ClipAudioInfo(
    val clipId: String,
    val startMs: Long,
    val durationMs: Long,
    val volumePercent: Int,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val isMuted: Boolean,
    /** Playback rate the phone and the file must agree on for this clip. */
    val speed: Float = 1f,
    /** The outgoing transition length, carried so the preview states what it cannot draw. */
    val transitionDurationMs: Long = 0L,
)

fun Clip.toClipAudioInfo(): ClipAudioInfo = ClipAudioInfo(
    clipId = id,
    startMs = startMs.coerceAtLeast(0L),
    durationMs = timelineDurationMs.coerceAtLeast(0L),
    volumePercent = volumePercent,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
    speed = speed.coerceAtLeast(Clip.MIN_SPEED),
    transitionDurationMs = transitionDurationMs,
)

/**
 * The clip-local fade envelope at [positionMs].
 *
 * Returns 0 at both clip boundaries, 1 outside the fade windows, and rises/falls
 * monotonically inside them. A muted clip is silent for its whole duration.
 */
fun fadeMultiplier(
    positionMs: Long,
    clipStartMs: Long,
    durationMs: Long,
    fadeInMs: Long,
    fadeOutMs: Long,
    isMuted: Boolean = false,
): Float {
    if (isMuted) return 0f
    if (durationMs <= 0L) return 0f

    val localMs = (positionMs - clipStartMs).coerceIn(0L, durationMs)
    val fadeIn = fadeInMs.coerceIn(0L, durationMs)
    val fadeOut = fadeOutMs.coerceIn(0L, durationMs)

    val rising = if (fadeIn <= 0L) {
        1f
    } else {
        (localMs.toFloat() / fadeIn.toFloat()).coerceIn(0f, 1f)
    }
    val falling = if (fadeOut <= 0L) {
        1f
    } else {
        ((durationMs - localMs).toFloat() / fadeOut.toFloat()).coerceIn(0f, 1f)
    }
    return min(rising, falling).coerceIn(0f, 1f)
}

/** Base gain from the clip's volume, ignoring the fade envelope. */
fun Clip.baseGain(): Float =
    volumePercent.coerceIn(0, Clip.MAX_VOLUME_PERCENT) / 100f
