package com.orbiter.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import com.orbiter.core.ui.theme.OrbiterTheme
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w1080dp-h1920dp-xhdpi")
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun project(id: String, name: String) = Project(
        id = id,
        name = name,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        durationMs = 42_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 3,
    )

    @Test
    fun `the empty state shows the reference guide message`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("My Projects").assertIsDisplayed()
        composeRule.onNodeWithText("See All").assertIsDisplayed()
        composeRule.onNodeWithText("Tap the Create New button to start editing!")
            .assertIsDisplayed()
    }

    @Test
    fun `the guide block is exactly 88 dp tall`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()
        val guide = composeRule.onNodeWithTag("home.guide").fetchSemanticsNode()
        val expected = with(composeRule.density) { HomeTokens.GuideHeight.toPx() }.roundToInt()
        assertEquals(expected, guide.size.height)
    }

    @Test
    fun `a project card measures 132 by 102 dp`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        projects = listOf(project("1", "Weekend cut")),
                    ),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()
        val card = composeRule.onNodeWithTag("project-card").fetchSemanticsNode()
        val expectedWidth =
            with(composeRule.density) { HomeTokens.CardWidth.toPx() }.roundToInt()
        val expectedHeight =
            with(composeRule.density) { HomeTokens.CardHeight.toPx() }.roundToInt()
        assertEquals(expectedWidth, card.size.width)
        assertEquals(expectedHeight, card.size.height)
    }
}
