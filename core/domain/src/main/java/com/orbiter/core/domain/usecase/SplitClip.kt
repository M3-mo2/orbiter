package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Clip
import java.util.UUID

class SplitClip(
    private val repository: ProjectRepository,
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(clipId: String, atMs: Long): List<Clip> {
        val clip = repository.getClip(clipId) ?: return emptyList()
        val timelineEnd = clip.startMs + clip.timelineDurationMs
        if (atMs <= clip.startMs || atMs >= timelineEnd) return listOf(clip)

        val leftTimelineMs = atMs - clip.startMs
        val rightTimelineMs = timelineEnd - atMs
        val safeSpeed = clip.speed.coerceAtLeast(Clip.MIN_SPEED)
        val sourceLengthMs = if (clip.trimEndMs > clip.trimStartMs) {
            clip.trimEndMs - clip.trimStartMs
        } else {
            clip.durationMs
        }
        val splitOffsetMs = (leftTimelineMs * safeSpeed).toLong()
            .coerceIn(0L, sourceLengthMs)
        val splitTrimMs = clip.trimStartMs + splitOffsetMs

        val left = clip.copy(
            durationMs = leftTimelineMs,
            trimEndMs = splitTrimMs,
        )
        val right = clip.copy(
            id = idProvider(),
            startMs = atMs,
            durationMs = rightTimelineMs,
            trimStartMs = splitTrimMs,
        )

        repository.updateClip(left)
        repository.insertClip(right)

        repository.getProject(clip.projectId)?.let { project ->
            repository.updateProject(
                project.copy(
                    updatedAt = clock(),
                    clipCount = project.clipCount + 1,
                ),
            )
        }
        return listOf(left, right)
    }
}
