package com.orbiter.feature.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
class LayerSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the popup is 160 by 196 dip and its text column is 104 dip`() {
        composeRule.setContent {
            LayerMenuPopup(onSelect = {})
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor.layerMenu.popup", useUnmergedTree = true)
            .assertWidthIsEqualTo(160.dp)
            .assertHeightIsEqualTo(196.dp)
        composeRule.onNodeWithTag("editor.layerMenu.column")
            .assertWidthIsEqualTo(104.dp)
    }

    @Test
    fun `the five rows are in the reference order, titled verbatim, at the measured heights`() {
        composeRule.setContent {
            LayerMenuPopup(onSelect = {})
        }
        composeRule.waitForIdle()

        assertEquals(
            listOf("Media", "Effect", "Sticker", "Text", "Handwriting"),
            LayerMenuItem.entries.map { it.label },
        )
        assertEquals(
            listOf(24.dp, 28.dp, 32.dp, 28.dp, 24.dp),
            LayerMenuItem.entries.map { it.height },
        )
        LayerMenuItem.entries.forEach { item ->
            composeRule.onNodeWithText(item.label).assertExists()
            composeRule.onNodeWithTag("editor.layerMenu.row.${item.name.lowercase()}")
                .assertHeightIsEqualTo(item.height)
        }
    }

    @Test
    fun `choosing Text emits a text layer and closes the popup`() {
        val events = mutableListOf<EditorEvent>()
        composeRule.setContent {
            var state by remember { mutableStateOf(EditorUiState(isLoading = false)) }
            EditorScreen(
                uiState = state,
                onEvent = { event ->
                    events.add(event)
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

        composeRule.onNodeWithText("Layer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor.layerMenu.popup", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithText("Text").performClick()
        composeRule.waitForIdle()

        assertTrue(events.any { it is EditorEvent.AddTextLayer })
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("editor.layerMenu.popup").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun `choosing Effect reports that it is not ready instead of doing nothing`() {
        val events = mutableListOf<EditorEvent>()
        composeRule.setContent {
            EditorScreen(
                uiState = EditorUiState(isLoading = false),
                onEvent = { events.add(it) },
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Layer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Effect").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Effect layers are not ready yet.").assertExists()
        composeRule.onNodeWithTag("editor.layerMenu.popup", useUnmergedTree = true).assertExists()
        assertTrue(events.none { it is EditorEvent.AddTextLayer })
        assertTrue(events.none { it is EditorEvent.AddStickerLayer })
    }

    @Test
    fun `a selected text layer is edited in the options panel and can apply to all`() {
        val events = mutableListOf<EditorEvent>()
        composeRule.setContent {
            EditorScreen(
                uiState = textLayerState(),
                onEvent = { events.add(it) },
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor.layer.options.textBox")
            .assertHeightIsEqualTo(44.dp)
        composeRule.onNodeWithTag("editor.layer.options.text").performTextInput("Hi")
        composeRule.waitForIdle()
        assertTrue(
            "typing appends to the layer's text, so the event should carry HelloHi: " +
                events.filterIsInstance<EditorEvent.SetLayerText>().map { it.text },
            events.any { it is EditorEvent.SetLayerText && it.text == "HelloHi" },
        )

        composeRule.onNodeWithTag("editor.layer.options.applyAll").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(events.any { it is ApplyTextStyleToAll && it.sourceLayerId == "text1" })
        composeRule.onNodeWithText("Applied to all text layers.").assertExists()
    }

    @Test
    fun `sticker guidance appears in order and disappears after a drag`() {
        var moved by mutableStateOf(false)
        composeRule.setContent {
            StickerGuidePanel(moved = moved)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor.sticker.guide").assertExists()
        StickerGuideLines.forEach { line ->
            composeRule.onNodeWithText(line).assertExists()
        }

        composeRule.runOnIdle { moved = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor.sticker.guide").assertDoesNotExist()
        StickerGuideLines.forEach { line ->
            composeRule.onNodeWithText(line).assertDoesNotExist()
        }
    }

    private fun textLayerState(): EditorUiState = EditorUiState(
        isLoading = false,
        projectName = "Text",
        tracks = listOf(
            TimelineTrack(
                key = "layer-text1",
                style = TimelineStyle.TEXT,
                blocks = listOf(
                    TimelineBlock(
                        id = "text1",
                        startMs = 1_000L,
                        durationMs = 3_000L,
                        trimStartMs = 1_000L,
                        trimEndMs = 4_000L,
                        sourceDurationMs = 4_000L,
                        speed = 1f,
                        title = "Hello",
                        style = TimelineStyle.TEXT,
                        editable = true,
                        isLayer = true,
                        layerText = "Hello",
                    ),
                ),
            ),
        ),
        totalDurationMs = 8_000L,
        selectedClipId = "text1",
    )
}
