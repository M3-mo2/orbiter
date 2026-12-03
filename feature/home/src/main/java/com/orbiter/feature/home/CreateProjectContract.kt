package com.orbiter.feature.home

import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Project

data class CreateProjectUiState(
    val name: String = DEFAULT_NAME,
    val aspectRatio: AspectRatio = AspectRatio.RATIO_16_9,
    val imageFit: ImageFit = ImageFit.FIT,
    val defaultPhotoDurationMs: Long = Project.DEFAULT_PHOTO_DURATION_MS,
    val defaultTransitionMs: Long = Project.DEFAULT_TRANSITION_MS,
    val advancedExpanded: Boolean = false,
    val isCreating: Boolean = false,
    val createdProjectId: String? = null,
) {
    companion object {
        const val DEFAULT_NAME = "Untitled"
    }
}

sealed interface CreateProjectEvent {
    data class SetName(val name: String) : CreateProjectEvent
    data class SelectAspectRatio(val aspectRatio: AspectRatio) : CreateProjectEvent
    data class SelectImageFit(val imageFit: ImageFit) : CreateProjectEvent
    data class SetPhotoDuration(val durationMs: Long) : CreateProjectEvent
    data class SetTransitionDuration(val durationMs: Long) : CreateProjectEvent
    data object ToggleAdvanced : CreateProjectEvent
    data object Create : CreateProjectEvent
    data object Close : CreateProjectEvent
    data object NavigationHandled : CreateProjectEvent
}
