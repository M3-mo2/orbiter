package com.orbiter.core.media

import com.orbiter.core.model.Clip
import com.orbiter.core.model.TransitionSpec

/**
 * Transition geometry shared by the timeline and the exporter.
 *
 * `androidx.media3.transformer.Composition` is not an audio-alignment container: it holds
 * several `EditedMediaItemSequence`s and gives the `VideoCompositorSettings` one input per
 * video sequence at a common presentation time. That is what lets a crossfade exist here:
 * two overlapping clips are two sequences, not one sequence with an impossible timestamp.
 */

/**
 * The duration at the boundary between [first] and [second]. The longer value wins so a
 * transition survives when only one side of the boundary stores it.
 */
fun transitionDurationBetween(first: Clip, second: Clip): Long =
    maxOf(
        first.transitionDurationMs.coerceAtLeast(0L),
        second.transitionDurationMs.coerceAtLeast(0L),
    )

/** Width in pixels of a transition marker at [pixelsPerSecond]. */
fun transitionMarkerWidthPx(durationMs: Long, pixelsPerSecond: Float): Float {
    val safePps = pixelsPerSecond.coerceAtLeast(0f)
    return (durationMs.coerceAtLeast(0L) / 1_000f * safePps).coerceAtLeast(0f)
}

/**
 * The horizontal range of the marker centred on [boundaryPx]. A zero-length transition
 * has an empty range, which is how the timeline hides it.
 */
fun transitionMarkerRangePx(
    boundaryPx: Float,
    durationMs: Long,
    pixelsPerSecond: Float,
): ClosedFloatingPointRange<Float> {
    val width = transitionMarkerWidthPx(durationMs, pixelsPerSecond)
    if (width <= 0f) return 0f..0f
    val half = width / 2f
    return (boundaryPx - half)..(boundaryPx + half)
}

/**
 * The maximum length a clip may use at its boundary with [neighbour]. With no neighbour
 * there is no boundary and therefore no room for a transition.
 */
fun maximumTransitionDurationMs(clip: Clip, neighbour: Clip?): Long =
    TransitionSpec.maximumDurationMs(
        firstClipDurationMs = clip.timelineDurationMs,
        secondClipDurationMs = neighbour?.timelineDurationMs ?: 0L,
    )
