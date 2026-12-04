package com.orbiter.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Project
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val projectCount: Int = 0,
    val isResetting: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: ProjectRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    /**
     * The flow is the only reader `ProjectRepository` offers, so the current list is kept here:
     * reset needs the ids, and asking the repository a second time would race the flow anyway.
     */
    private var projects: List<Project> = emptyList()

    init {
        viewModelScope.launch {
            repository.observeProjects().collect { observed ->
                projects = observed
                _uiState.update { it.copy(projectCount = observed.size) }
            }
        }
    }

    /** Deletes every project, and through the cascade every clip and layer with it. */
    fun resetApp() {
        if (_uiState.value.isResetting) return
        val toDelete = projects
        if (toDelete.isEmpty()) return
        _uiState.update { it.copy(isResetting = true) }
        viewModelScope.launch {
            toDelete.forEach { project ->
                repository.deleteProject(project.id)
            }
            _uiState.update { it.copy(isResetting = false, projectCount = 0) }
        }
    }
}
