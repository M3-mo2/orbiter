package com.orbiter.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.domain.usecase.CreateProject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CreateProjectViewModel @Inject constructor(
    repository: ProjectRepository,
) : ViewModel() {
    private val createProject = CreateProject(repository)

    private val _uiState = MutableStateFlow(CreateProjectUiState())
    val uiState: StateFlow<CreateProjectUiState> = _uiState.asStateFlow()

    fun onEvent(event: CreateProjectEvent) {
        when (event) {
            is CreateProjectEvent.SetName -> _uiState.update {
                it.copy(name = event.name)
            }

            is CreateProjectEvent.SelectAspectRatio -> _uiState.update {
                it.copy(aspectRatio = event.aspectRatio)
            }

            is CreateProjectEvent.SelectImageFit -> _uiState.update {
                it.copy(imageFit = event.imageFit)
            }

            is CreateProjectEvent.SetPhotoDuration -> _uiState.update {
                it.copy(defaultPhotoDurationMs = event.durationMs.coerceAtLeast(0L))
            }

            is CreateProjectEvent.SetTransitionDuration -> _uiState.update {
                it.copy(defaultTransitionMs = event.durationMs.coerceAtLeast(0L))
            }

            CreateProjectEvent.ToggleAdvanced -> _uiState.update {
                it.copy(advancedExpanded = !it.advancedExpanded)
            }

            CreateProjectEvent.Create -> create()
            CreateProjectEvent.Close -> Unit
            CreateProjectEvent.NavigationHandled -> _uiState.update {
                it.copy(createdProjectId = null)
            }
        }
    }

    private fun create() {
        val state = _uiState.value
        if (state.isCreating || state.createdProjectId != null) return
        _uiState.update { it.copy(isCreating = true) }
        viewModelScope.launch {
            val project = createProject(
                name = state.name,
                aspectRatio = state.aspectRatio,
                imageFit = state.imageFit,
                defaultPhotoDurationMs = state.defaultPhotoDurationMs,
                defaultTransitionMs = state.defaultTransitionMs,
            )
            _uiState.update {
                it.copy(isCreating = false, createdProjectId = project.id)
            }
        }
    }
}
