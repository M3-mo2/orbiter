package com.orbiter.feature.home

import com.orbiter.core.model.Project

data class HomeUiState(
    val projects: List<Project> = emptyList(),
    val isLoading: Boolean = true,
    val navigateToProjectId: String? = null,
)

sealed interface HomeEvent {
    data object NewProject : HomeEvent
    data object SeeAll : HomeEvent
    data class OpenProject(val projectId: String) : HomeEvent
    data object NavigationHandled : HomeEvent
}
