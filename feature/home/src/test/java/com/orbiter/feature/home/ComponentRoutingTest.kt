package com.orbiter.feature.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
@Config(sdk = [33], qualifiers = "w400dp-h800dp-xhdpi")
class ComponentRoutingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun project() = Project(
        id = "1",
        name = "Weekend cut",
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        durationMs = 42_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 3,
    )

    @Test
    fun `home draws its chrome with the shared components`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        projects = listOf(project()),
                        dialog = HomeDialog.Rename(projectId = "1", currentName = "Weekend cut"),
                        snackbarMessage = "Project renamed",
                    ),
                    onEvent = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home.tabs").assertExists()
        composeRule.onNodeWithTag("home.dialog").assertExists()
        composeRule.onNodeWithTag("home.rename-field").assertExists()
        composeRule.onNodeWithTag("home.snackbar").assertExists()
        composeRule.onNodeWithTag("home.dialog-confirm").assertExists()
    }

    @Test
    fun `create project draws its toolbar, field and button with the shared components`() {
        composeRule.setContent {
            OrbiterTheme {
                CreateProjectScreen(
                    uiState = CreateProjectUiState(),
                    onEvent = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create.toolbar").assertExists()
        composeRule.onNodeWithTag("project-name-field").assertExists()
        composeRule.onNodeWithTag("create-project-button").assertExists()
    }
}
