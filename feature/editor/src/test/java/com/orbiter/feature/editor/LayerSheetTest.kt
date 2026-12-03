package com.orbiter.feature.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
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
class LayerSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the sheet lists exactly the eight reference labels in order`() {
        render()

        composeRule.onNodeWithText("Layer").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                "Media",
                "Video",
                "Image",
                "Text",
                "Sticker",
                "Handwriting",
                "Effect",
                "Group",
            ),
            LayerMenuItem.entries.map { it.label },
        )
        assertEquals(
            8,
            composeRule.onAllNodesWithTag("editor.layer.item").fetchSemanticsNodes().size,
        )
        LayerMenuItem.entries.forEach { item ->
            composeRule.onNodeWithText(item.label).assertExists()
        }
    }

    private fun render() {
        composeRule.setContent {
            var state by remember { mutableStateOf(EditorUiState(isLoading = false)) }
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
}
