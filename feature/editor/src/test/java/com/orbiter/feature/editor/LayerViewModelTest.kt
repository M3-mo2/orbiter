package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LayerViewModelTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `adding a text layer inserts one row and one block at the playhead`() {
        val repository = LayerTestRepository(project())
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.Seek(1_500L))
        viewModel.onEvent(EditorEvent.AddTextLayer("Hello", fontSizeSp = 24f))
        drain()

        val layer = repository.layers().single()
        assertEquals(LayerKind.TEXT, layer.kind)
        assertEquals("Hello", layer.text)
        assertEquals(1_500L, layer.startMs)
        assertEquals(4_500L, layer.endMs)

        val layerTracks = viewModel.uiState.value.tracks.filter { it.key.startsWith("layer-") }
        assertEquals(1, layerTracks.size)
        assertEquals(1_500L, layerTracks.single().blocks.single().startMs)
    }

    @Test
    fun `adding a sticker layer picks the sticker kind`() {
        val repository = LayerTestRepository(project())
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.AddStickerLayer("star"))
        drain()

        val layer = repository.layers().single()
        assertEquals(LayerKind.STICKER, layer.kind)
        assertEquals("star", layer.stickerShape)
    }

    @Test
    fun `a layer block trim cannot go below 200 ms`() {
        val repository = LayerTestRepository(project())
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.AddTextLayer("Trim me"))
        drain()
        val layer = repository.layers().single()

        viewModel.onEvent(
            EditorEvent.TrimClip(
                clipId = layer.id,
                startMs = 0L,
                trimStartMs = 0L,
                trimEndMs = 100L,
            ),
        )
        drain()

        val trimmed = repository.layers().single()
        assertEquals(0L, trimmed.startMs)
        assertEquals(Layer.MIN_DURATION_MS, trimmed.endMs)
    }

    @Test
    fun `undo removes an added layer`() {
        val repository = LayerTestRepository(project())
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.AddTextLayer("Undo me"))
        drain()
        assertEquals(1, repository.layers().size)
        assertTrue(viewModel.uiState.value.canUndo)

        viewModel.onEvent(EditorEvent.Undo)
        drain()

        assertTrue(repository.layers().isEmpty())
        assertTrue(viewModel.uiState.value.tracks.none { it.key.startsWith("layer-") })
    }

    private fun viewModel(repository: ProjectRepository) = EditorViewModel(
        repository = repository,
        savedStateHandle = SavedStateHandle(),
        appContext = context,
    )

    private fun drain() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun project() = Project(
        id = "p1",
        name = "Layers",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 8_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 0,
        defaultLayerDurationMs = 3_000L,
    )
}

private class LayerTestRepository(initialProject: Project) : ProjectRepository {
    private var project = initialProject
    private val clips = linkedMapOf<String, Clip>()
    private val storedLayers = linkedMapOf<String, Layer>()
    private val graph = MutableStateFlow<ProjectGraph?>(null)

    init {
        refresh()
    }

    fun layers(): List<Layer> = storedLayers.values.toList()

    override fun observeProjects(): Flow<List<Project>> = MutableStateFlow(listOf(project))

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = graph

    override suspend fun getProject(projectId: String): Project? = project

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? = graph.value

    override suspend fun getClips(projectId: String): List<Clip> = clips.values.toList()

    override suspend fun getClip(clipId: String): Clip? = clips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> = storedLayers.values.filter {
        it.projectId == projectId || clips[it.clipId]?.projectId == projectId
    }

    override suspend fun insertProject(project: Project) {
        this.project = project
        refresh()
    }

    override suspend fun updateProject(project: Project) {
        this.project = project
        refresh()
    }

    override suspend fun deleteProject(projectId: String) {
        clips.clear()
        storedLayers.clear()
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
        refresh()
    }

    override suspend fun insertLayer(layer: Layer) {
        storedLayers[layer.id] = layer
        refresh()
    }

    override suspend fun updateLayer(layer: Layer) {
        storedLayers[layer.id] = layer
        refresh()
    }

    override suspend fun deleteLayer(layerId: String) {
        storedLayers.remove(layerId)
        refresh()
    }

    private fun refresh() {
        graph.value = ProjectGraph(
            project = project,
            clips = clips.values.sortedWith(compareBy(Clip::trackIndex, Clip::startMs)),
            layers = storedLayers.values.sortedWith(
                compareBy<Layer>({ it.startMs }, { it.zIndex }),
            ),
        )
    }
}
