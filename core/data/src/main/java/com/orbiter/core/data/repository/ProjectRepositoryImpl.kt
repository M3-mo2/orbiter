package com.orbiter.core.data.repository

import com.orbiter.core.data.db.dao.ClipDao
import com.orbiter.core.data.db.dao.LayerDao
import com.orbiter.core.data.db.dao.ProjectDao
import com.orbiter.core.data.mapper.toEntity
import com.orbiter.core.data.mapper.toModel
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProjectRepositoryImpl @Inject constructor(
    private val projectDao: ProjectDao,
    private val clipDao: ClipDao,
    private val layerDao: LayerDao,
) : ProjectRepository {
    override fun observeProjects(): Flow<List<Project>> =
        projectDao.observeProjects().map { projects -> projects.map { it.toModel() } }

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = combine(
        projectDao.observeProject(projectId),
        clipDao.observeClips(projectId),
        layerDao.observeLayersForProject(projectId),
    ) { project, clips, layers ->
        project?.let {
            ProjectGraph(
                project = it.toModel(),
                clips = clips.map { entity -> entity.toModel() },
                layers = layers.map { entity -> entity.toModel() },
            )
        }
    }

    override suspend fun getProject(projectId: String): Project? =
        projectDao.getProject(projectId)?.toModel()

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? {
        val project = projectDao.getProject(projectId) ?: return null
        return ProjectGraph(
            project = project.toModel(),
            clips = clipDao.getClips(projectId).map { it.toModel() },
            layers = layerDao.getLayersForProject(projectId).map { it.toModel() },
        )
    }

    override suspend fun getClips(projectId: String): List<Clip> =
        clipDao.getClips(projectId).map { it.toModel() }

    override suspend fun getClip(clipId: String): Clip? =
        clipDao.getClip(clipId)?.toModel()

    override suspend fun getLayers(projectId: String): List<Layer> =
        layerDao.getLayersForProject(projectId).map { it.toModel() }

    override suspend fun insertProject(project: Project) {
        projectDao.insert(project.toEntity())
    }

    override suspend fun updateProject(project: Project) {
        projectDao.update(project.toEntity())
    }

    override suspend fun deleteProject(projectId: String) {
        projectDao.deleteById(projectId)
    }

    override suspend fun insertClip(clip: Clip) {
        clipDao.insert(clip.toEntity())
    }

    override suspend fun updateClip(clip: Clip) {
        clipDao.update(clip.toEntity())
    }

    override suspend fun deleteClip(clipId: String) {
        clipDao.deleteById(clipId)
    }

    override suspend fun insertLayer(layer: Layer) {
        layerDao.insert(layer.toEntity())
    }

    override suspend fun updateLayer(layer: Layer) {
        layerDao.update(layer.toEntity())
    }

    override suspend fun deleteLayer(layerId: String) {
        layerDao.deleteById(layerId)
    }
}
