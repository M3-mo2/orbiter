package com.orbiter.core.domain.repository

import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<Project>>

    fun observeProjectGraph(projectId: String): Flow<ProjectGraph?>

    suspend fun getProject(projectId: String): Project?

    suspend fun getProjectGraph(projectId: String): ProjectGraph?

    suspend fun getClips(projectId: String): List<Clip>

    suspend fun getClip(clipId: String): Clip?

    suspend fun getLayers(projectId: String): List<Layer>

    suspend fun insertProject(project: Project)

    suspend fun updateProject(project: Project)

    suspend fun deleteProject(projectId: String)

    suspend fun insertClip(clip: Clip)

    suspend fun updateClip(clip: Clip)

    suspend fun deleteClip(clipId: String)

    suspend fun insertLayer(layer: Layer)

    suspend fun updateLayer(layer: Layer)

    suspend fun deleteLayer(layerId: String)
}
