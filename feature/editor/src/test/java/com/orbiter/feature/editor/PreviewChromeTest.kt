package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import androidx.media3.common.util.UnstableApi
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h1200dp-xhdpi")
class PreviewChromeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `no selected clip means no spinner strip`() {
        render(EditorUiState(isLoading = false))

        composeRule.onNodeWithTag("editor.durationSpinner").assertDoesNotExist()
    }

    @Test
    fun `selecting a clip shows the spinner with that clip's duration`() {
        render(selectedState())

        composeRule.onNodeWithTag("editor.durationSpinner").assertExists()
        composeRule.onNodeWithText("00:04.0").assertExists()
    }

    @Test
    fun `the filter slider stays hidden for a clip without an effect`() {
        render(selectedState(effect = null))

        composeRule.onNodeWithTag("editor.filterSlider").assertDoesNotExist()
    }

    @Test
    fun `the filter slider appears for a clip with an effect`() {
        render(selectedState(effect = EffectSpec(EffectType.BLUR_GAUSSIAN, 0.5f)))

        composeRule.onNodeWithTag("editor.filterSlider").assertExists()
    }

    @Test
    fun `fullscreen hides the timeline and the tool row`() {
        render(selectedState().copy(isFullscreen = true))

        composeRule.onNodeWithTag("editor.timeline").assertDoesNotExist()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("editor.tool").fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithTag("editor.expand").assertExists()
    }

    private fun render(initial: EditorUiState) {
        composeRule.setContent {
            EditorScreen(
                uiState = initial,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    private fun selectedState(effect: EffectSpec? = null): EditorUiState = EditorUiState(
        isLoading = false,
        projectName = "Preview",
        tracks = listOf(
            TimelineTrack(
                key = "video",
                style = TimelineStyle.VIDEO,
                blocks = listOf(
                    TimelineBlock(
                        id = "c1",
                        startMs = 0L,
                        durationMs = 4_000L,
                        trimStartMs = 0L,
                        trimEndMs = 4_000L,
                        sourceDurationMs = 4_000L,
                        speed = 1f,
                        title = "c1",
                        style = TimelineStyle.VIDEO,
                        editable = true,
                        sourceUri = "content://video/c1",
                        effect = effect,
                    ),
                ),
            ),
        ),
        totalDurationMs = 8_000L,
        compositionDurationMs = 8_000L,
        selectedClipId = "c1",
    )
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DurationSpinnerViewModelTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `a duration past the source length clamps instead of going negative`() {
        val repository = DurationRepository()
        val viewModel = EditorViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            appContext = context,
        )
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.SetClipDuration("c1", 99_999L))
        drain()

        val longClip = runBlocking { repository.getClip("c1") }
        val longDuration = longClip?.timelineDurationMs ?: -1L
        assertTrue("trim end must not pass the source", (longClip?.trimEndMs ?: 0L) <= 4_000L)
        assertTrue("duration must stay positive", longDuration > 0L)

        viewModel.onEvent(EditorEvent.SetClipDuration("c1", -5_000L))
        drain()

        val shortClip = runBlocking { repository.getClip("c1") }
        assertTrue("trim range keeps its floor", (shortClip?.trimEndMs ?: 0L) >= 200L)
        assertTrue("duration must not be negative", (shortClip?.timelineDurationMs ?: -1L) > 0L)
    }

    private fun drain() {
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }
}

private class DurationRepository : ProjectRepository {
    private val project = Project(
        id = "p1",
        name = "Duration",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 4_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 1,
    )
    private val clips = mutableMapOf(
        "c1" to Clip(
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
        ),
    )

    override fun observeProjects(): Flow<List<Project>> = flowOf(listOf(project))
    override fun observeProjectGraph(projectId: String): Flow<ProjectGraph?> = flowOf(graph())
    override suspend fun getProject(projectId: String): Project = project
    override suspend fun getProjectGraph(projectId: String): ProjectGraph = graph()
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

    private fun graph() = ProjectGraph(
        project = project,
        clips = clips.values.toList(),
        layers = emptyList(),
    )
}
