package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository

/**
 * Removes a clip and ripples the later clips on the same track left so the
 * timeline has no hole where the clip used to be.
 */
class DeleteClip(
    private val repository: ProjectRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(clipId: String): Boolean {
        val clip = repository.getClip(clipId) ?: return false
        val removedMs = clip.timelineDurationMs.coerceAtLeast(0L)

        repository.deleteClip(clipId)

        val siblings = repository.getClips(clip.projectId)
            .filter { it.trackIndex == clip.trackIndex && it.startMs >= clip.startMs }
        siblings.forEach { later ->
            val shifted = (later.startMs - removedMs).coerceAtLeast(clip.startMs)
            if (shifted != later.startMs) {
                repository.updateClip(later.copy(startMs = shifted))
            }
        }

        repository.getProject(clip.projectId)?.let { project ->
            val remaining = repository.getClips(clip.projectId)
            val endMs = remaining.maxOfOrNull { it.startMs + it.timelineDurationMs } ?: 0L
            repository.updateProject(
                project.copy(
                    updatedAt = clock(),
                    clipCount = remaining.size,
                    durationMs = endMs,
                ),
            )
        }
        return true
    }
}
