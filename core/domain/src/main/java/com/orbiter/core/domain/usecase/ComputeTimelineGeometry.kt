package com.orbiter.core.domain.usecase

import com.orbiter.core.model.Clip

data class TimelineClipGeometry(
    val clipId: String,
    val startMs: Long,
    val durationMs: Long,
    val x: Float,
    val width: Float,
)

data class TimelineGeometry(
    val totalDurationMs: Long,
    val clips: List<TimelineClipGeometry>,
)

class ComputeTimelineGeometry {
    operator fun invoke(clips: List<Clip>): TimelineGeometry {
        if (clips.isEmpty()) {
            return TimelineGeometry(totalDurationMs = 0L, clips = emptyList())
        }

        val entries = clips.map { clip ->
            GeometryEntry(
                clip = clip,
                startMs = clip.startMs.coerceAtLeast(0L),
                durationMs = clip.timelineDurationMs,
            )
        }
        val totalDurationMs = entries.maxOf { it.startMs + it.durationMs }

        if (totalDurationMs <= 0L) {
            return TimelineGeometry(
                totalDurationMs = 0L,
                clips = entries.map {
                    TimelineClipGeometry(
                        clipId = it.clip.id,
                        startMs = it.startMs,
                        durationMs = it.durationMs,
                        x = 0f,
                        width = 0f,
                    )
                },
            )
        }

        return TimelineGeometry(
            totalDurationMs = totalDurationMs,
            clips = entries.map {
                TimelineClipGeometry(
                    clipId = it.clip.id,
                    startMs = it.startMs,
                    durationMs = it.durationMs,
                    x = it.startMs.toFloat() / totalDurationMs.toFloat(),
                    width = it.durationMs.toFloat() / totalDurationMs.toFloat(),
                )
            },
        )
    }

    private data class GeometryEntry(
        val clip: Clip,
        val startMs: Long,
        val durationMs: Long,
    )
}
