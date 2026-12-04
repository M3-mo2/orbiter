package com.orbiter.feature.editor

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The full-screen text field, measured against `res/layout/fullscreeninput.xml`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FullScreenInputTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the field is as tall as the reference says`() {
        composeRule.setContent {
            FullScreenInput(initialText = "Hello", fontFamily = null, onConfirm = {}, onCancel = {})
        }
        composeRule.waitForIdle()
        // 105.0dip in fullscreeninput.xml.
        composeRule.onNodeWithTag("fullscreenInput.field").assertHeightIsEqualTo(105.dp)
    }

    @Test
    fun `ok reports the typed text`() {
        var confirmed: String? = null
        composeRule.setContent {
            FullScreenInput(
                initialText = "Hello",
                fontFamily = null,
                onConfirm = { confirmed = it },
                onCancel = {},
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fullscreenInput.field").performTextInput(" there")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreenInput.ok").performClick()

        assertEquals("Hello there", confirmed)
    }

    @Test
    fun `cancel reports nothing`() {
        var confirmed: String? = null
        var cancelled = false
        composeRule.setContent {
            FullScreenInput(
                initialText = "Hello",
                fontFamily = null,
                onConfirm = { confirmed = it },
                onCancel = { cancelled = true },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fullscreenInput.cancel").performClick()

        assertTrue("cancel must be reported", cancelled)
        assertEquals("cancel must not confirm", null, confirmed)
    }

    @Test
    fun `the caret starts at the end of the existing text`() {
        var confirmed: String? = null
        composeRule.setContent {
            FullScreenInput(
                initialText = "Hello",
                fontFamily = null,
                onConfirm = { confirmed = it },
                onCancel = {},
            )
        }
        composeRule.waitForIdle()

        // Typing without moving the caret must append, which is the bug the 44dp box already hit.
        composeRule.onNodeWithTag("fullscreenInput.field").performTextInput("!")
        composeRule.onNodeWithTag("fullscreenInput.ok").performClick()

        assertEquals("Hello!", confirmed)
    }
}
