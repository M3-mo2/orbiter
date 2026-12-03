package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ClipLayerOptionsTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `opacity 0_5 survives closing and reopening the editor`() {
        val repository = ClipLayerOptionsRepository(listOf(clip("c1", startMs = 0L)))
        val first = viewModel(repository)
        first.open("p1")
        drain()

        first.onEvent(EditorEvent.SetClipOpacity("c1", 0.5f))
        drain()
        assertEquals(0.5f, runBlocking { repository.getClip("c1")!!.opacity }, 0.0001f)

        val reopened = viewModel(repository)
        reopened.open("p1")
        drain()

        val block = reopened.uiState.value.tracks
            .flatMap { it.blocks }
            .first { it.id == "c1" }
        assertEquals(0.5f, block.opacity, 0.0001f)
    }

    @Test
    fun `raising an audio clip moves it one track when the target is free`() {
        val repository = ClipLayerOptionsRepository(
            listOf(
                clip("v", startMs = 0L, trackIndex = 0),
                clip("a", startMs = 0L, trackIndex = 1),
                clip("b", startMs = 5_000L, trackIndex = 2),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.MoveClipLayer("a", LayerMove.LOWER))
        drain()

        assertEquals(2, runBlocking { repository.getClip("a")!!.trackIndex })
    }

    @Test
    fun `a layer move into an occupied lane is refused`() {
        val repository = ClipLayerOptionsRepository(
            listOf(
                clip("a", startMs = 0L, durationMs = 3_000L),
                clip("b", startMs = 0L, durationMs = 3_000L),
                clip("c", startMs = 1_000L, durationMs = 1_000L),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.MoveClipLayer("a", LayerMove.LOWER))
        drain()

        val unchanged = runBlocking { repository.getClip("a")!! }
        assertEquals(0L, unchanged.startMs)
        assertEquals(0, unchanged.trackIndex)
    }

    @Test
    fun `a video clip lowered into a free slot reaches the next lane`() {
        val repository = ClipLayerOptionsRepository(
            listOf(
                clip("a", startMs = 0L, durationMs = 3_000L),
                clip("c", startMs = 1_000L, durationMs = 1_000L),
                clip("z", startMs = 3_000L, durationMs = 1_000L),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.MoveClipLayer("z", LayerMove.LOWER))
        drain()

        val lanes = repository.clips().videoLanes().map { lane -> lane.map { it.id } }
        assertEquals(listOf("a"), lanes[0])
        assertEquals(listOf("c", "z"), lanes[1])
    }

    @Test
    fun `to front and to back reach the first and last audio track`() {
        val repository = ClipLayerOptionsRepository(
            listOf(
                clip("a", startMs = 0L, durationMs = 1_000L, trackIndex = 1),
                clip("b", startMs = 1_000L, durationMs = 1_000L, trackIndex = 2),
                clip("c", startMs = 2_000L, durationMs = 1_000L, trackIndex = 3),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.MoveClipLayer("b", LayerMove.TO_FRONT))
        drain()
        assertEquals(1, runBlocking { repository.getClip("b")!!.trackIndex })

        viewModel.onEvent(EditorEvent.MoveClipLayer("b", LayerMove.TO_BACK))
        drain()
        assertEquals(3, runBlocking { repository.getClip("b")!!.trackIndex })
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

    private fun clip(
        id: String,
        startMs: Long,
        durationMs: Long = 4_000L,
        trackIndex: Int = 0,
    ) = Clip(
        id = id,
        projectId = "p1",
        trackIndex = trackIndex,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "content://video/$id",
        trimStartMs = 0L,
        trimEndMs = durationMs,
        speed = 1f,
        volumePercent = 100,
    )
}

private class ClipLayerOptionsRepository(initialClips: List<Clip>) : ProjectRepository {
    private var project = Project(
        id = "p1",
        name = "Options",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 8_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = initialClips.size,
    )
    private val storedClips = initialClips.associateBy { it.id }.toMutableMap()
    private val storedLayers = linkedMapOf<String, Layer>()
    private val graph = MutableStateFlow<ProjectGraph?>(null)

    init {
        refresh()
    }

    fun clips(): List<Clip> = storedClips.values.toList()

    override fun observeProjects(): Flow<List<Project>> = MutableStateFlow(listOf(project))

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = graph

    override suspend fun getProject(projectId: String): Project = project

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? = graph.value

    override suspend fun getClips(projectId: String): List<Clip> = storedClips.values.toList()

    override suspend fun getClip(clipId: String): Clip? = storedClips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> =
        storedLayers.values.toList()

    override suspend fun insertProject(project: Project) {
        this.project = project
        refresh()
    }

    override suspend fun updateProject(project: Project) {
        this.project = project
        refresh()
    }

    override suspend fun deleteProject(projectId: String) = Unit

    override suspend fun insertClip(clip: Clip) {
        storedClips[clip.id] = clip
        refresh()
    }

    override suspend fun updateClip(clip: Clip) {
        storedClips[clip.id] = clip
        refresh()
    }

    override suspend fun deleteClip(clipId: String) {
        storedClips.remove(clipId)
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
            clips = storedClips.values.sortedWith(compareBy(Clip::trackIndex, Clip::startMs)),
            layers = storedLayers.values.toList(),
        )
    }
}
