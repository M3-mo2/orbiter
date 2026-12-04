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
    /**
     * @param sourceDurationMs the media's own length, or null when it has none — a still photo.
     *   A photo is not a five-second video, so null selects the project's
     *   [com.orbiter.core.model.Project.defaultPhotoDurationMs] instead of a constant.
     * @param applyDefaultTransition when the clip lands directly after another one in the same
     *   lane, the project's [com.orbiter.core.model.Project.defaultTransitionMs] becomes the
     *   outgoing transition, which is what the reference does when footage is appended.
     */
    suspend operator fun invoke(
        projectId: String,
        uri: String,
        atMs: Long,
        sourceDurationMs: Long? = null,
        applyDefaultTransition: Boolean = true,
    ): Clip? {
        val project = repository.getProject(projectId) ?: return null
        val clips = repository.getClips(projectId)
        val lastTrack = clips.maxOfOrNull { it.trackIndex } ?: 0
        val startMs = atMs.coerceAtLeast(0L)
        // A known length wins; an unknown one is a still, and the project says how long those last.
        val durationMs = (sourceDurationMs ?: project.defaultPhotoDurationMs).coerceAtLeast(1L)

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

        // The clip that this one follows becomes the transition's outgoing side. The ceiling is
        // the same one the picker enforces: half the shorter of the two clips, so a default that
        // is longer than the footage cannot produce a transition the editor would refuse.
        if (applyDefaultTransition && project.defaultTransitionMs > 0L) {
            val previous = clips.filter { it.trackIndex == clip.trackIndex }
                .filter { it.startMs + it.timelineDurationMs >= startMs - TRANSITION_SNAP_MS }
                .filter { it.id != clip.id }
                .maxByOrNull { it.startMs }
            if (previous != null) {
                val ceiling = minOf(previous.timelineDurationMs, clip.timelineDurationMs) / 2
                val duration = minOf(project.defaultTransitionMs, ceiling)
                if (duration > 0L) {
                    repository.updateClip(
                        previous.copy(
                            transition = previous.transition
                                ?: com.orbiter.core.model.TransitionType.CROSSFADE,
                            transitionDurationMs = duration,
                        ),
                    )
                }
            }
        }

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
        /** Only for a caller that has no project, such as a test of the use case alone. */
        const val DEFAULT_CLIP_DURATION_MS = 5_000L

        /** Two clips closer than this are considered adjacent, as the timeline's own snapping is. */
        private const val TRANSITION_SNAP_MS = 50L
    }
}
