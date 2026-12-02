package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Project

class RenameProject(
    private val repository: ProjectRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(projectId: String, name: String): Project? {
        val project = repository.getProject(projectId) ?: return null
        val newName = name.trim()
        if (newName.isEmpty() || newName == project.name) return project

        val updated = project.copy(name = newName, updatedAt = clock())
        repository.updateProject(updated)
        return updated
    }
}
