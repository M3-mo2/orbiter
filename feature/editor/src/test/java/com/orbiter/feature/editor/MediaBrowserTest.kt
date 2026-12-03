package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.unit.dp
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h1200dp-xhdpi")
class MediaBrowserTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `grid measurements are the reference's 120x70 cells at 4 dp`() {
        assertEquals(120.dp, MediaBrowserTokens.cellWidth)
        assertEquals(70.dp, MediaBrowserTokens.cellHeight)
        assertEquals(4.dp, MediaBrowserTokens.gridSpace)
        assertEquals(50.dp, MediaBrowserTokens.categoryWidth)
        assertEquals(130.dp, MediaBrowserTokens.albumWidth)
        assertEquals(16.dp, MediaBrowserTokens.iconSize)
        assertEquals(MediaBrowserTokens.cellWidth, MediaBrowserTokens.CELL_WIDTH)
        assertEquals(MediaBrowserTokens.gridSpace, MediaBrowserTokens.GRID_SPACING)
    }

    @Test
    fun `the ten categories are in the reference order`() {
        assertEquals(
            listOf(
                "Albums",
                "Artists",
                "Music",
                "Folders",
                "Recorded",
                "SFX",
                "Songs",
                "Genres",
                "Short Music",
                "Theme Music",
            ),
            MediaCategory.entries.map { it.label },
        )
        assertEquals(10, MediaCategory.entries.size)
    }

    @Test
    fun `an empty category shows the reference message instead of a blank grid`() {
        composeRule.setContent {
            MediaBrowserScreen(
                allItems = emptyList(),
                onClose = {},
                onAdd = {},
                initialCategory = MediaCategory.ALBUMS,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(MEDIA_BROWSER_EMPTY_MESSAGE).assertExists()
        composeRule.onNodeWithTag("messageView").assertExists()
        composeRule.onNodeWithTag("mediaBrowser.grid").assertDoesNotExist()
    }

    @Test
    fun `selecting two items then Add reports them in selection order`() {
        val items = listOf(
            item("a", "First clip", dateAdded = 1_000L),
            item("b", "Second clip", dateAdded = 2_000L),
        )
        var added: List<String> = emptyList()

        composeRule.setContent {
            MediaBrowserScreen(
                allItems = items,
                onClose = {},
                onAdd = { added = it },
            )
        }
        composeRule.waitForIdle()

        val cells = composeRule.onAllNodesWithTag("mediaBrowser.cell")
        assertEquals(2, cells.fetchSemanticsNodes().size)
        // Pick the older item first, then the newer one, and keep that order.
        cells[1].performClick()
        cells[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mediaBrowser.selectionCount").assertExists()
        composeRule.onNodeWithTag("mediaBrowser.add").performClick()

        assertEquals(listOf("content://a", "content://b"), added)
    }

    @Test
    fun `a browser batch inserts two clips in order as one undo step`() {
        val repository = BrowserTestRepository(project())
        val viewModel = EditorViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            appContext = context,
        )
        viewModel.open("p1")
        drainUntil { !viewModel.uiState.value.isLoading }

        viewModel.onEvent(EditorEvent.Seek(1_000L))
        viewModel.onEvent(EditorEvent.AddMediaBatch(listOf("content://a", "content://b")))
        drainUntil { repository.clips().size == 2 }

        val clips = repository.clips().sortedBy { it.startMs }
        assertEquals(2, clips.size)
        assertEquals(listOf("content://a", "content://b"), clips.map { it.sourceUri })
        assertEquals(1_000L, clips[0].startMs)
        assertEquals(
            clips[0].startMs + clips[0].timelineDurationMs,
            clips[1].startMs,
        )
        assertTrue(viewModel.uiState.value.canUndo)

        viewModel.onEvent(EditorEvent.Undo)
        drainUntil { repository.clips().isEmpty() }
        assertTrue(repository.clips().isEmpty())
        assertFalse(viewModel.uiState.value.canUndo)
    }

    private fun item(id: String, name: String, dateAdded: Long) = MediaBrowserItem(
        id = "content://$id",
        uri = "content://$id",
        displayName = name,
        kind = MediaKind.VIDEO,
        durationMs = 4_000L,
        dateAddedMs = dateAdded,
    )

    private fun project() = Project(
        id = "p1",
        name = "Browser",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 0L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 0,
    )

    private fun drainUntil(predicate: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(10)
        }
    }
}

private class BrowserTestRepository(initialProject: Project) : ProjectRepository {
    private var project = initialProject
    private val clips = linkedMapOf<String, Clip>()
    private val layers = linkedMapOf<String, Layer>()
    private val graph = MutableStateFlow<ProjectGraph?>(null)

    init {
        refresh()
    }

    fun clips(): List<Clip> = clips.values.toList()

    override fun observeProjects(): Flow<List<Project>> = MutableStateFlow(listOf(project))

    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = graph

    override suspend fun getProject(projectId: String): Project? = project

    override suspend fun getProjectGraph(projectId: String): ProjectGraph? = graph.value

    override suspend fun getClips(projectId: String): List<Clip> =
        clips.values.sortedWith(compareBy(Clip::trackIndex, Clip::startMs))

    override suspend fun getClip(clipId: String): Clip? = clips[clipId]

    override suspend fun getLayers(projectId: String): List<Layer> = layers.values.toList()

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
        layers.clear()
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
        graph.value = ProjectGraph(
            project = project,
            clips = clips.values.sortedWith(compareBy(Clip::trackIndex, Clip::startMs)),
            layers = layers.values.toList(),
        )
    }
}
