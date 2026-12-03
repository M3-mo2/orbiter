package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EditorEffectUndoTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `applying an effect then undoing restores the previous clip state`() {
        val original = clip()
        val repository = InMemoryRepository(project(), listOf(original))
        val viewModel = EditorViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            appContext = context,
        )

        viewModel.open("p1")
        drain()

        viewModel.onEvent(
            EditorEvent.ApplyClipEffect(
                "c1",
                EffectSpec(EffectType.BLUR_GAUSSIAN, 0.4f),
            ),
        )
        drain()

        assertEquals(
            EffectSpec(EffectType.BLUR_GAUSSIAN, 0.4f),
            runBlocking { repository.getClip("c1")?.effect },
        )

        viewModel.onEvent(EditorEvent.Undo)
        drain()

        assertNull(runBlocking { repository.getClip("c1")?.effect })
        assertEquals(original, runBlocking { repository.getClip("c1") })
    }

    private fun drain() {
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun project() = Project(
        id = "p1",
        name = "Effects",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 4_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 1,
    )

    private fun clip() = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "content://video/c1",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = 100,
    )
}

private class InMemoryRepository(
    private val project: Project,
    initialClips: List<Clip>,
) : ProjectRepository {
    private val clips = initialClips.associateBy { it.id }.toMutableMap()

    override fun observeProjects(): Flow<List<Project>> = flowOf(listOf(project))

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = flowOf(
        ProjectGraph(project = project, clips = clips.values.toList(), layers = emptyList()),
    )

    override suspend fun getProject(projectId: String): Project = project

    override suspend fun getProjectGraph(projectId: String): ProjectGraph = ProjectGraph(
        project = project,
        clips = clips.values.toList(),
        layers = emptyList(),
    )

    override suspend fun getClips(projectId: String): List<Clip> = clips.values.toList()

    override suspend fun getClip(clipId: String): Clip? = clips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> = emptyList()

    override suspend fun insertProject(project: Project) = Unit

    override suspend fun updateProject(project: Project) = Unit

    override suspend fun deleteProject(projectId: String) = Unit

    override suspend fun insertClip(clip: Clip) {
        clips[clip.id] = clip
    }

    override suspend fun updateClip(clip: Clip) {
        clips[clip.id] = clip
    }

    override suspend fun deleteClip(clipId: String) {
        clips.remove(clipId)
    }

    override suspend fun insertLayer(layer: Layer) = Unit

    override suspend fun updateLayer(layer: Layer) = Unit

    override suspend fun deleteLayer(layerId: String) = Unit
}
