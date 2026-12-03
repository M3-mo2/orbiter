package com.orbiter.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: ProjectRepository,
) : ViewModel() {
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
            HomeEvent.SeeAll -> Unit
            is HomeEvent.OpenProject -> _uiState.update {
                it.copy(navigateToProjectId = event.projectId)
            }

            HomeEvent.NavigationHandled -> _uiState.update {
                it.copy(navigateToProjectId = null)
            }
        }
    }
}
