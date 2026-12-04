package com.orbiter.feature.editor

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Record action is offered only when a recorder was supplied.
 *
 * A Record button that cannot record is the defect this project keeps finding, so the browser
 * takes a nullable callback and hides the affordance when it is null — on a device with no camera
 * app the user sees no button rather than one that apologises.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MediaBrowserRecordTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val item = MediaBrowserItem(
        id = "1",
        uri = "content://media/1",
        displayName = "clip.mp4",
        kind = MediaKind.VIDEO,
        durationMs = 4_000L,
        dateAddedMs = 0L,
    )

    @Test
    fun `recording is offered when a recorder exists`() {
        var recorded = 0
        composeRule.setContent {
            MediaBrowserScreen(
                allItems = listOf(item),
                onClose = {},
                onAdd = {},
                onRecord = { recorded++ },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mediaBrowser.record").assertExists().performClick()
        assertTrue("the record action must reach the caller", recorded == 1)
    }

    @Test
    fun `recording is absent when there is no recorder`() {
        composeRule.setContent {
            MediaBrowserScreen(
                allItems = listOf(item),
                onClose = {},
                onAdd = {},
                onRecord = null,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mediaBrowser.record").assertDoesNotExist()
    }
}
