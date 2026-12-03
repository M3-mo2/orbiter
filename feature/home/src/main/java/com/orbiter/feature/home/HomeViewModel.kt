package com.orbiter.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.domain.usecase.CreateProject
import com.orbiter.core.domain.usecase.DeleteProject
import com.orbiter.core.domain.usecase.RenameProject
import com.orbiter.core.model.Project
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ProjectRepository,
) : ViewModel() {
    private val createProject = CreateProject(repository)
    private val renameProject = RenameProject(repository)
    private val deleteProject = DeleteProject(repository)

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeProjects().collect { projects ->
                _uiState.update { state ->
                    state.copy(projects = projects, isLoading = false)
                }
            }
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.NewProject -> Unit
            is HomeEvent.OpenProject -> _uiState.update {
                it.copy(navigateToProjectId = event.projectId)
            }

            is HomeEvent.LongPressProject -> _uiState.update {
                it.copy(dialog = HomeDialog.Actions(event.project.id, event.project.name))
            }

            is HomeEvent.DuplicateProject -> duplicateProject(event.projectId)
            HomeEvent.DismissDialog -> _uiState.update { it.copy(dialog = null) }
            is HomeEvent.StartRename -> _uiState.update {
                it.copy(dialog = HomeDialog.Rename(event.projectId, event.currentName))
            }

            is HomeEvent.StartDelete -> _uiState.update {
                it.copy(dialog = HomeDialog.Delete(event.projectId, event.name))
            }

            is HomeEvent.ConfirmRename -> confirmRename(event.projectId, event.name)
            is HomeEvent.ConfirmDelete -> confirmDelete(event.projectId)
            HomeEvent.DismissSnackbar -> _uiState.update { it.copy(snackbarMessage = null) }
            HomeEvent.NavigationHandled -> _uiState.update {
                it.copy(navigateToProjectId = null)
            }
        }
    }

    private fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            val source = repository.getProject(projectId)
            if (source != null) {
                createProject(
                    name = copyName(source.name, _uiState.value.projects),
                    aspectRatio = source.aspectRatio,
                    imageFit = source.imageFit,
                    defaultPhotoDurationMs = source.defaultPhotoDurationMs,
                    defaultTransitionMs = source.defaultTransitionMs,
                )
            }
            _uiState.update {
                it.copy(dialog = null, snackbarMessage = "Project duplicated")
            }
        }
    }

    private fun confirmRename(projectId: String, name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) {
                renameProject(projectId, name)
            }
            _uiState.update {
                it.copy(dialog = null, snackbarMessage = "Project renamed")
            }
        }
    }

    private fun confirmDelete(projectId: String) {
        viewModelScope.launch {
            deleteProject(projectId)
            _uiState.update {
                it.copy(dialog = null, snackbarMessage = "Project deleted")
            }
        }
    }

    private fun copyName(name: String, projects: List<Project>): String {
        val used = projects.mapTo(mutableSetOf()) { it.name }
        var index = 2
        var candidate = "$name copy"
        while (candidate in used) {
            candidate = "$name copy $index"
            index++
        }
        return candidate
    }
}
