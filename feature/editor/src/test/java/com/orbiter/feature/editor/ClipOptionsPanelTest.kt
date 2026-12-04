package com.orbiter.feature.editor

import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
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
class ClipOptionsPanelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the eleven labels appear in the reference order`() {
        render(events = mutableListOf())

        assertEquals(
            listOf(
                "Trim / Split",
                "Speed",
                "Volume",
                "Crop",
                "Rotate / Mirroring",
                "Color",
                "Filter",
                "Opacity",
                "Fade",
                "Layer",
                "Animation",
            ),
            ClipOption.entries.map { it.label },
        )
        assertEquals(
            11,
            composeRule.onAllNodesWithTag("editor.clipOption").fetchSemanticsNodes().size,
        )
        ClipOption.entries.forEach { option ->
            composeRule.onNodeWithText(option.label).assertExists()
        }
    }

    @Test
    fun `moving Speed to 2x emits one speed event`() {
        val events = mutableListOf<EditorEvent>()
        render(events)

        composeRule.onNodeWithTag("editor.speed.slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                setProgress(2f)
            }
        composeRule.waitForIdle()

        val speedEvents = events.filterIsInstance<EditorEvent.SetClipSpeed>()
        assertEquals("one slider release is one event", 1, speedEvents.size)
        assertEquals(2f, speedEvents.single().speed, 0.0001f)
    }

    @Test
    fun `Reverse is not offered because the player cannot run a clip backwards`() {
        render(events = mutableListOf())

        composeRule.onNodeWithTag("editor.speed.reverse").assertDoesNotExist()
        composeRule.onNodeWithText("Reverse").assertDoesNotExist()
    }

    @Test
    fun `the Crop chips dispatch the chosen ratio`() {
        val events = mutableListOf<EditorEvent>()
        render(events)

        composeRule.onNodeWithTag("editor.crop.9:16").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(EditorEvent.SetAspectRatio(AspectRatio.RATIO_9_16)),
            events,
        )
    }

    @Test
    fun `the new controls dispatch their events`() {
        val events = mutableListOf<EditorEvent>()
        render(events)

        composeRule.onNodeWithTag("editor.fade.in.plus").performClick()
        composeRule.onNodeWithTag("editor.fade.out.plus").performClick()
        composeRule.onNodeWithTag("editor.layer.raise").performClick()
        composeRule.waitForIdle()

        assertEquals(100L, events.filterIsInstance<EditorEvent.SetClipFadeIn>().single().fadeInMs)
        assertEquals(100L, events.filterIsInstance<EditorEvent.SetClipFadeOut>().single().fadeOutMs)
        assertEquals(
            EditorEvent.MoveClipLayer("c1", LayerMove.RAISE),
            events.single { it is EditorEvent.MoveClipLayer },
        )
    }

    @Test
    fun `opacity fade layer and animation are all enabled`() {
        // All four were once disabled with reasons that were either wrong (Opacity, Fade, Layer)
        // or true at the time (Animation had no motion presets). All four now do something, so the
        // assertion is that there is no disabled row left among them.
        val previouslyDisabled = listOf(
            ClipOption.OPACITY,
            ClipOption.FADE,
            ClipOption.LAYER,
            ClipOption.ANIMATION,
        )
        assertEquals(4, previouslyDisabled.count { it.isEnabled })
        assertTrue(previouslyDisabled.none { !it.isEnabled })
        render(events = mutableListOf())

        composeRule.onNodeWithTag("editor.motion.fade_in").assertExists()
        listOf(
            "editor.opacity.slider",
            "editor.fade.in",
            "editor.fade.out",
            "editor.layer.raise",
            "editor.layer.lower",
            "editor.layer.to_front",
            "editor.layer.to_back",
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).assertExists()
        }
    }

    @Test
    fun `every row the panel cannot honour is disabled and says why`() {
        // Animation used to be the single disabled row; it now drives a layer's motion, so the
        // assertion is no longer "Animation is the one" but "nothing is disabled without a reason"
        // — the rule that outlives any particular row.
        val disabled = ClipOption.entries.filterNot { it.isEnabled }
        disabled.forEach { option ->
            assertTrue(
                "${option.label} is disabled but states no reason",
                !option.disabledReason.isNullOrBlank(),
            )
        }
        render(events = mutableListOf())

        assertEquals(
            disabled.size,
            composeRule.onAllNodesWithTag("editor.clipOption.reason").fetchSemanticsNodes().size,
        )
        disabled.forEach { option ->
            composeRule.onNodeWithText(option.disabledReason!!).assertExists()
        }
    }

    private fun render(events: MutableList<EditorEvent>) {
        composeRule.setContent {
            ClipOptionsPanel(
                block = block(),
                aspectRatio = AspectRatio.RATIO_16_9,
                playheadMs = 1_500L,
                onEvent = { events += it },
                modifier = Modifier.fillMaxSize(),
            )
        }
        composeRule.waitForIdle()
    }

    private fun block() = TimelineBlock(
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
    )
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h1200dp-xhdpi")
class ClipOptionsViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `Speed becomes 2x and one undo restores the previous speed`() {
        val repository = OptionsRepository()
        val viewModel = EditorViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            appContext = context,
        )
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.SetClipSpeed("c1", 2f))
        drain()

        assertEquals(2f, runBlocking { repository.getClip("c1")?.speed })
        assertTrue("a control change is undoable", viewModel.uiState.value.canUndo)

        viewModel.onEvent(EditorEvent.Undo)
        drain()

        assertEquals(1f, runBlocking { repository.getClip("c1")?.speed })
    }

    @Test
    fun `the Crop ratio changes the project and the preview state`() {
        val repository = OptionsRepository()
        val viewModel = EditorViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            appContext = context,
        )
        viewModel.open("p1")
        drain()

        viewModel.onEvent(EditorEvent.SetAspectRatio(AspectRatio.RATIO_9_16))
        drain()

        assertEquals(AspectRatio.RATIO_9_16, viewModel.uiState.value.aspectRatio)
        assertEquals(AspectRatio.RATIO_9_16, runBlocking { repository.getProject("p1")?.aspectRatio })
    }

    @Test
    fun `the editor preview follows the selected aspect ratio`() {
        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    EditorUiState(
                        isLoading = false,
                        tracks = listOf(
                            TimelineTrack(
                                key = "video",
                                style = TimelineStyle.VIDEO,
                                blocks = listOf(
                                    OptionsRepository.clip().toTimelineBlock(TimelineStyle.VIDEO),
                                ),
                            ),
                        ),
                        selectedClipId = "c1",
                        aspectRatio = AspectRatio.RATIO_16_9,
                    ),
                )
            }
            EditorScreen(
                uiState = state,
                onEvent = { event ->
                    if (event is EditorEvent.SetAspectRatio && event.aspectRatio != null) {
                        state = state.copy(aspectRatio = event.aspectRatio)
                    }
                },
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()

        val before = composeRule
            .onNodeWithTag("editor.previewFrame")
            .fetchSemanticsNode()
            .size
        composeRule.onNodeWithTag("editor.crop.9:16").performClick()
        composeRule.waitForIdle()
        val after = composeRule
            .onNodeWithTag("editor.previewFrame")
            .fetchSemanticsNode()
            .size

        // The height is bounded by the preview container, so switching to 9:16 can only narrow
        // the frame. The contract is the resulting aspect, not the direction each side moved.
        assertTrue(
            "the preview frame should narrow: $before -> $after",
            after.width < before.width,
        )
        val ratio = after.width.toFloat() / after.height.toFloat()
        assertTrue(
            "the frame should be 9:16 after the crop, was ${after.width}x${after.height}",
            kotlin.math.abs(ratio - 9f / 16f) < 0.02f,
        )
    }

    private fun drain() {
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }
}

private class OptionsRepository : ProjectRepository {
    private var project = Project(
        id = "p1",
        name = "Options",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 4_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 1,
    )
    private val clips = mutableMapOf("c1" to clip())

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

    override suspend fun updateProject(project: Project) {
        this.project = project
    }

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

    companion object {
        fun clip() = Clip(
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
}
