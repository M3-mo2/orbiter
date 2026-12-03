package com.orbiter.feature.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h1200dp-xhdpi")
class EditorStructureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val referenceTools = listOf(
        "Media Browser",
        "Layer",
        "Audio",
        "REC",
        "Camcorder",
        "Camera",
    )

    @Test
    fun `the tool row exposes exactly the six reference labels in order`() {
        render(EditorUiState(isLoading = false))

        assertEquals(referenceTools, EditorTool.entries.map { it.label })
        assertEquals(6, composeRule.onAllNodesWithTag("editor.tool").fetchSemanticsNodes().size)
        referenceTools.forEach { label ->
            composeRule.onNodeWithText(label).assertExists()
        }
    }

    @Test
    fun `opening Media Browser shows the ten reference category tabs`() {
        render(EditorUiState(isLoading = false))

        composeRule.onNodeWithText("Media Browser").performClick()
        composeRule.waitForIdle()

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
        assertEquals(
            10,
            composeRule.onAllNodesWithTag("editor.category").fetchSemanticsNodes().size,
        )
        MediaCategory.entries.forEach { category ->
            composeRule.onNodeWithText(category.label).assertExists()
        }
    }

    @Test
    fun `a selected clip shows the eleven reference option rows in order`() {
        render(selectedClipState())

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
        // "Layer" names both a tool in the strip and a row in this panel, exactly as it does in
        // the reference, so the assertion has to say which one it means.
        ClipOption.entries.forEach { option ->
            composeRule.onNode(
                hasText(option.label) and hasAnyAncestor(hasTestTag("editor.optionsPanel")),
            ).assertExists()
        }
    }

    @Test
    fun `clearing the selection shows the project-level options`() {
        render(selectedClipState())

        composeRule.onNodeWithTag("editor.panel.close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor.optionsPanel").assertExists()
        composeRule.onNodeWithTag("editor.projectOptions.note").assertExists()
        composeRule.onNodeWithText("These options apply to the whole project.").assertExists()
    }

    private fun render(initial: EditorUiState) {
        composeRule.setContent {
            var state by remember { mutableStateOf(initial) }
            EditorScreen(
                uiState = state,
                onEvent = { event ->
                    if (event is EditorEvent.SelectClip) {
                        state = state.copy(selectedClipId = event.clipId)
                    }
                },
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    private fun selectedClipState(): EditorUiState = EditorUiState(
        isLoading = false,
        projectName = "Structure",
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
                    ),
                ),
            ),
        ),
        totalDurationMs = 8_000L,
        selectedClipId = "c1",
    )
}
