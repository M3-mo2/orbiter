package com.orbiter.feature.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.common.util.UnstableApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real editor screen on the JVM. This is the closest thing to opening the
 * editor on a phone: composition runs, layout runs, and a crash surfaces as a JUnit
 * failure with the offending line instead of an app that closes with no message.
 *
 * `ROBOLECTRIC_GRAPHICS_MODE=NATIVE` is set in the build so the drawing phase runs too;
 * without it the screen composes but never draws, which would hide draw-phase crashes.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
class EditorScreenRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `an empty editor renders without throwing`() {
        composeRule.setContent {
            EditorScreen(
                uiState = EditorUiState(isLoading = false),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `a loading editor renders without throwing`() {
        composeRule.setContent {
            EditorScreen(
                uiState = EditorUiState(isLoading = true),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }
}
