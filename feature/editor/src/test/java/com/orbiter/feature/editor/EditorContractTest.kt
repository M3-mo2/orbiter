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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EditorContractTest {

    private fun clip(
        id: String,
        startMs: Long,
        durationMs: Long = 4_000L,
        trackIndex: Int = 0,
    ): Clip = Clip(
        id = id,
        projectId = "p1",
        trackIndex = trackIndex,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "content://video/$id.mp4",
        trimStartMs = 0L,
        trimEndMs = durationMs,
        speed = 1f,
        volumePercent = 100,
    )

    @Test
    fun `a clip between two others shares the first lane`() {
        val clips = listOf(
            clip("a", startMs = 0L),
            clip("b", startMs = 2_000L),
            clip("c", startMs = 5_000L),
        )

        val lanes = clips.videoLanes()
        val videoTracks = clips.toTimelineTracks(layers = emptyList())
            .filter { it.style == TimelineStyle.VIDEO }

        assertEquals(2, lanes.size)
        assertEquals(listOf("a", "c"), lanes[0].map { it.id })
        assertEquals(listOf("b"), lanes[1].map { it.id })
        assertEquals(2, videoTracks.size)
    }

    @Test
    fun `four mutually overlapping clips open four lanes`() {
        val clips = listOf(
            clip("a", startMs = 0L),
            clip("b", startMs = 1_000L),
            clip("c", startMs = 2_000L),
            clip("d", startMs = 3_000L),
        )

        val lanes = clips.videoLanes()
        val videoTracks = clips.toTimelineTracks(layers = emptyList())
            .filter { it.style == TimelineStyle.VIDEO }

        assertEquals(4, lanes.size)
        assertEquals(4, videoTracks.size)
        assertEquals(listOf("a", "b", "c", "d"), lanes.map { it.single().id })
    }

    @Test
    fun `touching clips share one lane`() {
        val clips = listOf(
            clip("a", startMs = 0L, durationMs = 4_000L),
            clip("b", startMs = 4_000L, durationMs = 4_000L),
        )

        val lanes = clips.videoLanes()

        assertEquals(1, lanes.size)
        assertEquals(listOf("a", "b"), lanes.single().map { it.id })
    }

    @Test
    fun `an empty list has no video lanes`() {
        assertTrue(emptyList<Clip>().videoLanes().isEmpty())
        assertTrue(emptyList<Clip>().toTimelineTracks(emptyList()).isEmpty())
    }

    @Test
    fun `input order does not change the lanes`() {
        val clips = listOf(
            clip("a", startMs = 0L),
            clip("b", startMs = 2_000L),
            clip("c", startMs = 5_000L),
        )

        val forward = clips.videoLanes().map { lane -> lane.map { it.id } }
        val reversed = clips.reversed().videoLanes().map { lane -> lane.map { it.id } }

        assertEquals(forward, reversed)
    }

    @Test
    fun `each lane becomes one video track keyed by lane`() {
        val clips = listOf(
            clip("a", startMs = 0L),
            clip("b", startMs = 2_000L),
            clip("c", startMs = 5_000L),
        )

        val videoTracks = clips.toTimelineTracks(layers = emptyList())
            .filter { it.style == TimelineStyle.VIDEO }

        assertEquals(listOf("video-0", "video-1"), videoTracks.map { it.key })
        assertEquals(listOf("a", "c"), videoTracks[0].blocks.map { it.id })
        assertEquals(listOf("b"), videoTracks[1].blocks.map { it.id })
    }

    @Test
    fun `a one lane project still emits exactly one video track`() {
        val clips = listOf(clip("only", startMs = 0L))

        val videoTracks = clips.toTimelineTracks(layers = emptyList())
            .filter { it.style == TimelineStyle.VIDEO }

        assertEquals(1, videoTracks.size)
        assertEquals("video-0", videoTracks.single().key)
        assertEquals(listOf("only"), videoTracks.single().blocks.map { it.id })
    }

    @Test
    fun `a video move into a fully occupied lane is refused`() {
        val repository = ContractTestRepository(
            project = project(),
            initialClips = listOf(
                clip("a", startMs = 0L, durationMs = 2_000L),
                clip("b", startMs = 0L, durationMs = 2_000L),
                clip("c", startMs = 2_000L, durationMs = 2_000L),
                clip("d", startMs = 2_000L, durationMs = 2_000L),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(
            EditorEvent.MoveClip(
                clipId = "a",
                newStartMs = 0L,
                newTrackIndex = 1,
            ),
        )
        drain()

        val moved = repository.clip("a")
        assertEquals(0L, moved.startMs)
        assertEquals(0, moved.trackIndex)
        val lanes = repository.clips().videoLanes().map { lane -> lane.map { it.id } }
        assertEquals(listOf("a", "c"), lanes[0])
        assertEquals(listOf("b", "d"), lanes[1])
        assertFalse(lanes[0].contains("b"))
    }

    @Test
    fun `a video move to a free slot on another lane lands there`() {
        val repository = ContractTestRepository(
            project = project(),
            initialClips = listOf(
                clip("a", startMs = 0L, durationMs = 2_000L),
                clip("b", startMs = 0L, durationMs = 2_000L),
                clip("c", startMs = 2_000L, durationMs = 2_000L),
                clip("d", startMs = 4_000L, durationMs = 2_000L),
            ),
        )
        val viewModel = viewModel(repository)
        viewModel.open("p1")
        drain()

        viewModel.onEvent(
            EditorEvent.MoveClip(
                clipId = "a",
                newStartMs = 2_000L,
                newTrackIndex = 1,
            ),
        )
        drain()

        val moved = repository.clip("a")
        assertEquals(2_000L, moved.startMs)
        assertEquals(0, moved.trackIndex)
        assertTrue(repository.clips().videoLanes().any { lane ->
            lane.any { it.id == "a" } &&
                lane.none { it.id != "a" && it.startMs < moved.startMs + it.timelineDurationMs &&
                    moved.startMs < it.startMs + it.timelineDurationMs }
        })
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
        name = "Lanes",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 8_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 0,
    )

    private val context: Context get() = ApplicationProvider.getApplicationContext()
}

private class ContractTestRepository(
    private val project: Project,
    initialClips: List<Clip>,
) : ProjectRepository {
    private val clips: LinkedHashMap<String, Clip> =
        initialClips.associateByTo(linkedMapOf()) { it.id }
    private val storedLayers = linkedMapOf<String, Layer>()
    private val graph = MutableStateFlow<ProjectGraph?>(null)

    init {
        refresh()
    }

    fun clips(): List<Clip> = clips.values.toList()

    fun clip(id: String): Clip = clips.getValue(id)

    override fun observeProjects(): Flow<List<Project>> = MutableStateFlow(listOf(project))

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = graph

    override suspend fun getProject(projectId: String): Project? = project

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? = graph.value

    override suspend fun getClips(projectId: String): List<Clip> = clips.values.toList()

    override suspend fun getClip(clipId: String): Clip? = clips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> = storedLayers.values.toList()

    override suspend fun insertProject(project: Project) = Unit

    override suspend fun updateProject(project: Project) = Unit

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
            project = project.copy(clipCount = clips.size),
            clips = clips.values.sortedWith(compareBy(Clip::trackIndex, Clip::startMs)),
            layers = storedLayers.values.toList(),
        )
    }
}
