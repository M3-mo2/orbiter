package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Clip
import java.util.UUID

class AddClip(
    private val repository: ProjectRepository,
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
    private val defaultDurationMs: Long = DEFAULT_CLIP_DURATION_MS,
) {
    suspend operator fun invoke(
        projectId: String,
        uri: String,
        atMs: Long,
        sourceDurationMs: Long = defaultDurationMs,
    ): Clip? {
        val project = repository.getProject(projectId) ?: return null
        val clips = repository.getClips(projectId)
        val lastTrack = clips.maxOfOrNull { it.trackIndex } ?: 0
        val startMs = atMs.coerceAtLeast(0L)
        val durationMs = sourceDurationMs.coerceAtLeast(1L)

        val clip = Clip(
            id = idProvider(),
            projectId = projectId,
            trackIndex = lastTrack,
            startMs = startMs,
            durationMs = durationMs,
            sourceUri = uri,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            speed = 1f,
            volumePercent = 100,
        )
        repository.insertClip(clip)

        val projectEnd = startMs + clip.timelineDurationMs
        repository.updateProject(
            project.copy(
                updatedAt = clock(),
                clipCount = project.clipCount + 1,
                durationMs = maxOf(project.durationMs, projectEnd),
            ),
        )
        return clip
    }

    companion object {
        const val DEFAULT_CLIP_DURATION_MS = 5_000L
    }
}
