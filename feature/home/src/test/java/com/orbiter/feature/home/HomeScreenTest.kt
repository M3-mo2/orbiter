package com.orbiter.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import com.orbiter.core.ui.theme.OrbiterTheme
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

    private fun project(
        id: String,
        name: String,
        updatedAt: Long = 1_700_000_000_000L,
        durationMs: Long = 42_000L,
        clipCount: Int = 3,
    ) = Project(
        id = id,
        name = name,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        durationMs = durationMs,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = clipCount,
    )

    @Test
    fun `the empty state renders`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nothing here yet").assertIsDisplayed()
        composeRule.onAllNodesWithText("New project").onFirst().assertExists()
    }

    @Test
    fun `three projects fill the recent section`() {
        val projects = listOf(
            project("1", "Weekend cut"),
            project("2", "Beach day"),
            project("3", "Night lapse"),
        )

        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false, projects = projects),
                    onEvent = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Recent projects").assertIsDisplayed()
        composeRule.onAllNodesWithTag("recent-project-card").assertCountEquals(3)
    }

    @Test
    fun `a long press exposes rename and delete`() {
        var state by mutableStateOf(
            HomeUiState(
                isLoading = false,
                projects = listOf(project("1", "Weekend cut")),
            ),
        )

        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = state,
                    onEvent = { event ->
                        when (event) {
                            is HomeEvent.LongPressProject -> state = state.copy(
                                dialog = HomeDialog.Actions(
                                    projectId = event.project.id,
                                    name = event.project.name,
                                ),
                            )

                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithTag("recent-project-card")
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Rename").assertExists()
        composeRule.onNodeWithText("Delete").assertExists()
    }
}
