package com.orbiter.feature.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.orbiter.core.ui.theme.OrbiterTheme
import org.junit.Assert.assertEquals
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

    @Test
    fun `the four tabs are the reference titles in the reference order`() {
        assertEquals(
            listOf("Home", "Search", "Create", "Me"),
            HomeTab.entries.map { it.title },
        )
    }

    @Test
    fun `home draws its header and create action`() {
        composeRule.setContent {
            OrbiterTheme {
                HomeScreen(
                    uiState = HomeUiState(isLoading = false),
                    onEvent = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home.header").assertExists()
        composeRule.onNodeWithTag("home.see-all").assertExists()
        composeRule.onNodeWithTag("home.create-new").assertExists()
    }
}
