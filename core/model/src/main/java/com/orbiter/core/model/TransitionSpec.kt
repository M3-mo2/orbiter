package com.orbiter.core.model

import kotlin.math.min

/**
 * A transition between two adjacent clips.
 *
 * The duration is measured in timeline milliseconds and is the only property the editor
 * can presently make real. Zero means there is no transition. The upper bound is half the
 * shorter of the two adjacent clips, which is the reference's refusal rule: a transition
 * longer than that has no frames left to blend on one side.
 */
data class TransitionSpec(
    val type: TransitionType = TransitionType.CROSSFADE,
    val durationMs: Long,
) {
    constructor(durationMs: Long) : this(
        type = TransitionType.CROSSFADE,
        durationMs = durationMs,
    )

    val isActive: Boolean get() = durationMs > 0L

    companion object {
        const val MIN_DURATION_MS = 0L

        /** The reference's `transition_no_space` refusal, written in our own words. */
        const val NO_SPACE_REASON =
            "Unable to apply transition: there is not enough room between the clips."

        /** The shortest of the two clips may give up at most half of its length. */
        fun maximumDurationMs(
            firstClipDurationMs: Long,
            secondClipDurationMs: Long,
        ): Long {
            val shorter = min(firstClipDurationMs, secondClipDurationMs).coerceAtLeast(0L)
            return shorter / 2L
        }

        /** Resolves a requested length against the two adjacent clips. */
        fun resolveDuration(
            requestedMs: Long,
            firstClipDurationMs: Long,
            secondClipDurationMs: Long,
        ): TransitionDurationResult {
            val requested = requestedMs.coerceAtLeast(MIN_DURATION_MS)
            val maximum = maximumDurationMs(firstClipDurationMs, secondClipDurationMs)
            return if (requested > maximum) {
                TransitionDurationResult.Refused(NO_SPACE_REASON)
            } else {
                TransitionDurationResult.Applied(requested)
            }
        }

        /** Alias with the verb a caller checking a picker value usually reaches for. */
        fun validateDuration(
            requestedMs: Long,
            firstClipDurationMs: Long,
            secondClipDurationMs: Long,
        ): TransitionDurationResult = resolveDuration(
            requestedMs = requestedMs,
            firstClipDurationMs = firstClipDurationMs,
            secondClipDurationMs = secondClipDurationMs,
        )
    }
}

sealed interface TransitionDurationResult {
    data class Applied(val durationMs: Long) : TransitionDurationResult

    data class Refused(val reason: String) : TransitionDurationResult
}

/** Alias kept for callers that prefer a verb at the call site. */
fun resolveTransitionDuration(
    requestedMs: Long,
    firstClipDurationMs: Long,
    secondClipDurationMs: Long,
): TransitionDurationResult = TransitionSpec.resolveDuration(
    requestedMs = requestedMs,
    firstClipDurationMs = firstClipDurationMs,
    secondClipDurationMs = secondClipDurationMs,
)

fun validateTransitionDuration(
    requestedMs: Long,
    firstClipDurationMs: Long,
    secondClipDurationMs: Long,
): TransitionDurationResult = TransitionSpec.validateDuration(
    requestedMs = requestedMs,
    firstClipDurationMs = firstClipDurationMs,
    secondClipDurationMs = secondClipDurationMs,
)
