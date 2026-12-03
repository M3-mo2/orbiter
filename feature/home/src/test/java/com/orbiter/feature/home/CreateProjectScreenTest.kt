package com.orbiter.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.ui.theme.OrbiterTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w1080dp-h1920dp-xhdpi")
class CreateProjectScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the seven ratios are present and exactly one is selected`() {
        composeRule.setContent {
            OrbiterTheme {
                CreateProjectScreen(
                    uiState = CreateProjectUiState(),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()

        AspectRatio.entries.forEach { ratio ->
            composeRule.onNodeWithText(ratio.label).assertExists()
        }
        composeRule.onNodeWithTag("ratio-16:9").assertIsSelected()
        composeRule.onAllNodes(isSelected()).assertCountEquals(1)
    }

    @Test
    fun `the advanced section is collapsed by default and expands`() {
        var state by mutableStateOf(CreateProjectUiState())

        composeRule.setContent {
            OrbiterTheme {
                CreateProjectScreen(
                    uiState = state,
                    onEvent = { event ->
                        if (event == CreateProjectEvent.ToggleAdvanced) {
                            state = state.copy(advancedExpanded = !state.advancedExpanded)
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Crop Setting").assertDoesNotExist()

        composeRule.onNodeWithTag("advanced-toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Crop Setting").assertIsDisplayed()
        composeRule.onNodeWithText("Photo Duration").assertIsDisplayed()
        composeRule.onNodeWithText("Transition Duration").assertIsDisplayed()
    }

    @Test
    fun `the six labels appear in the reference order when advanced is open`() {
        composeRule.setContent {
            OrbiterTheme {
                CreateProjectScreen(
                    uiState = CreateProjectUiState(advancedExpanded = true),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()

        val labels = listOf(
            "New Project",
            "Aspect Ratio",
            "Advanced",
            "Crop Setting",
            "Photo Duration",
            "Transition Duration",
        )
        val tops = labels.map { label ->
            composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top
        }
        tops.zipWithNext().forEach { (above, below) ->
            assertTrue("$labels must be laid out top to bottom", below >= above)
        }
    }
}
