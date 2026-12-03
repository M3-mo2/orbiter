package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Project
import java.util.UUID

class CreateProject(
    private val repository: ProjectRepository,
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        name: String,
        aspectRatio: AspectRatio = AspectRatio.RATIO_16_9,
        imageFit: ImageFit = ImageFit.FIT,
        defaultPhotoDurationMs: Long = Project.DEFAULT_PHOTO_DURATION_MS,
        defaultTransitionMs: Long = Project.DEFAULT_TRANSITION_MS,
        defaultLayerDurationMs: Long = Project.DEFAULT_LAYER_DURATION_MS,
    ): Project {
        val now = clock()
        val project = Project(
            id = idProvider(),
            name = name.trim().ifEmpty { DEFAULT_NAME },
            createdAt = now,
            updatedAt = now,
            durationMs = 0L,
            aspectRatio = aspectRatio,
            clipCount = 0,
            defaultPhotoDurationMs = defaultPhotoDurationMs,
            defaultTransitionMs = defaultTransitionMs,
            imageFit = imageFit,
            defaultLayerDurationMs = defaultLayerDurationMs,
        )
        repository.insertProject(project)
        return project
    }

    companion object {
        const val DEFAULT_NAME = "Untitled project"
    }
}
