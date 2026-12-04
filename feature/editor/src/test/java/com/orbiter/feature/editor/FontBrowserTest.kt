package com.orbiter.feature.editor

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The font browser is a screen with a 150dip rail, and the preview player is a viewer with
 * fading chrome. Both are exercised here without a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FontBrowserTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `choosing a font reports the family and the default reports empty`() {
        val picked = mutableListOf<String>()
        composeRule.setContent {
            FontBrowser(
                selectedFamily = null,
                onPick = { picked.add(it) },
                onClose = {},
            )
        }
        composeRule.waitForIdle()

        // Serif is a documented platform family and resolves on every device.
        composeRule.onNodeWithTag("fonts.row.serif").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("picking serif reports it: $picked", picked.contains("serif"))

        composeRule.onNodeWithTag("fonts.row.default").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("the default row reports an empty family: $picked", picked.contains(""))
    }

    @Test
    fun `search narrows the list`() {
        composeRule.setContent {
            FontBrowser(selectedFamily = null, onPick = {}, onClose = {})
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fonts.row.monospace").assertExists()

        composeRule.onNodeWithTag("fonts.search").performTextInput("mono")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fonts.row.monospace").assertExists()
        composeRule.onNodeWithTag("fonts.row.casual").assertDoesNotExist()
    }

    @Test
    fun `the current family is marked and closing is reported`() {
        var closed = false
        composeRule.setContent {
            FontBrowser(
                selectedFamily = "serif",
                onPick = {},
                onClose = { closed = true },
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Selected").assertExists()
        composeRule.onNodeWithTag("fonts.close").performClick()
        assertTrue("close reports", closed)
    }

    @Test
    fun `the rail switches category`() {
        composeRule.setContent {
            FontBrowser(selectedFamily = null, onPick = {}, onClose = {})
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fonts.category.serif").performClick()
        composeRule.waitForIdle()
        // Serif is in the Serif group; a sans-only family must be gone.
        composeRule.onNodeWithTag("fonts.row.serif").assertExists()
        composeRule.onNodeWithTag("fonts.row.roboto-thin").assertDoesNotExist()
    }
}

/** The preview's clock is part of what the user reads, so it is tested rather than eyeballed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PreviewClockTest {

    @Test
    fun `the clock reads minutes and seconds`() {
        assertTrue(previewClock(0L) == "0:00")
        assertTrue(previewClock(1_000L) == "0:01")
        assertTrue(previewClock(61_000L) == "1:01")
        assertTrue(previewClock(600_000L) == "10:00")
    }

    @Test
    fun `a negative position reads as zero`() {
        assertTrue(previewClock(-500L) == "0:00")
    }
}
