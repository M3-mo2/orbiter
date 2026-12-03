package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeProjectRepository : ProjectRepository {
    private val projects = linkedMapOf<String, Project>()
    private val clips = linkedMapOf<String, Clip>()
    private val layers = linkedMapOf<String, Layer>()
    private val projectFlow = MutableStateFlow<List<Project>>(emptyList())
    private val graphFlow = MutableStateFlow<ProjectGraph?>(null)

    override fun observeProjects(): Flow<List<Project>> = projectFlow

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = graphFlow

    override suspend fun getProject(projectId: String): Project? = projects[projectId]

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? {
        val project = projects[projectId] ?: return null
        return ProjectGraph(
            project = project,
            clips = clips.values.filter { it.projectId == projectId }
                .sortedWith(compareBy(Clip::trackIndex, Clip::startMs)),
            layers = layers.values.filter { layer ->
                layer.projectId == projectId || clips[layer.clipId]?.projectId == projectId
            },
        )
    }

    override suspend fun getClips(projectId: String): List<Clip> =
        clips.values.filter { it.projectId == projectId }
            .sortedWith(compareBy(Clip::trackIndex, Clip::startMs))

    override suspend fun getClip(clipId: String): Clip? = clips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> =
        layers.values.filter { layer ->
            layer.projectId == projectId || clips[layer.clipId]?.projectId == projectId
        }

    override suspend fun insertProject(project: Project) {
        projects[project.id] = project
        refresh()
    }

    override suspend fun updateProject(project: Project) {
        projects[project.id] = project
        refresh()
    }

    override suspend fun deleteProject(projectId: String) {
        projects.remove(projectId)
        val removedClips = clips.values.filter { it.projectId == projectId }.map { it.id }
        removedClips.forEach { clips.remove(it) }
        layers.entries.removeAll { it.value.clipId in removedClips || it.value.projectId == projectId }
        refresh()
    }

    override suspend fun insertClip(clip: Clip) {
        clips[clip.id] = clip
        refresh()
    }

    override suspend fun updateClip(clip: Clip) {
        clips[clip.id] = clip
        refresh()
    }

    override suspend fun deleteClip(clipId: String) {
        clips.remove(clipId)
        layers.entries.removeAll { it.value.clipId == clipId }
        refresh()
    }

    override suspend fun insertLayer(layer: Layer) {
        layers[layer.id] = layer
        refresh()
    }

    override suspend fun updateLayer(layer: Layer) {
        layers[layer.id] = layer
        refresh()
    }

    override suspend fun deleteLayer(layerId: String) {
        layers.remove(layerId)
        refresh()
    }

    private fun refresh() {
        projectFlow.value = projects.values.sortedByDescending { it.updatedAt }
        graphFlow.value = null
    }
}
