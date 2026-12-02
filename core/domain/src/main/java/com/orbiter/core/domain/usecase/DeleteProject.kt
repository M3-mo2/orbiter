package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository

class DeleteProject(
    private val repository: ProjectRepository,
) {
    suspend operator fun invoke(projectId: String) {
        repository.deleteProject(projectId)
    }
}
