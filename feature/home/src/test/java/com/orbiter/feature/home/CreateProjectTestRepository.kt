package com.orbiter.feature.home

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class CreateProjectTestRepository : ProjectRepository {
    val projects = mutableListOf<Project>()
    private val projectFlow = MutableStateFlow<List<Project>>(emptyList())

    override fun observeProjects(): Flow<List<Project>> = projectFlow

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> =
        MutableStateFlow<ProjectGraph?>(null)

    override suspend fun getProject(projectId: String): Project? =
        projects.firstOrNull { it.id == projectId }

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? = null

    override suspend fun getClips(projectId: String): List<Clip> = emptyList()

    override suspend fun getClip(clipId: String): Clip? = null

    override suspend fun getLayers(projectId: String): List<Layer> = emptyList()

    override suspend fun insertProject(project: Project) {
        projects.removeAll { it.id == project.id }
        projects.add(project)
        projectFlow.value = projects.toList()
    }

    override suspend fun updateProject(project: Project) {
        insertProject(project)
    }

    override suspend fun deleteProject(projectId: String) {
        projects.removeAll { it.id == projectId }
        projectFlow.value = projects.toList()
    }

    override suspend fun insertClip(clip: Clip) = Unit

    override suspend fun updateClip(clip: Clip) = Unit

    override suspend fun deleteClip(clipId: String) = Unit

    override suspend fun insertLayer(layer: Layer) = Unit

    override suspend fun updateLayer(layer: Layer) = Unit

    override suspend fun deleteLayer(layerId: String) = Unit
}
