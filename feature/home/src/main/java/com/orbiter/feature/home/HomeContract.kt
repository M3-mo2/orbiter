package com.orbiter.feature.home

import com.orbiter.core.model.Project

data class HomeUiState(
    val projects: List<Project> = emptyList(),
    val isLoading: Boolean = true,
    val dialog: HomeDialog? = null,
    val navigateToProjectId: String? = null,
    val snackbarMessage: String? = null,
)

sealed interface HomeDialog {
    data class Actions(val projectId: String, val name: String) : HomeDialog
    data class Rename(val projectId: String, val currentName: String) : HomeDialog
    data class Delete(val projectId: String, val name: String) : HomeDialog
}

sealed interface HomeEvent {
    data object NewProject : HomeEvent
    data class OpenProject(val projectId: String) : HomeEvent
    data class LongPressProject(val project: Project) : HomeEvent
    data class DuplicateProject(val projectId: String) : HomeEvent
    data object DismissDialog : HomeEvent
    data class StartRename(val projectId: String, val currentName: String) : HomeEvent
    data class StartDelete(val projectId: String, val name: String) : HomeEvent
    data class ConfirmRename(val projectId: String, val name: String) : HomeEvent
    data class ConfirmDelete(val projectId: String) : HomeEvent
    data object DismissSnackbar : HomeEvent
    data object NavigationHandled : HomeEvent
}
