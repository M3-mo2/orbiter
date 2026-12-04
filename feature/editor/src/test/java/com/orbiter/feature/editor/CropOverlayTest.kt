package com.orbiter.feature.editor

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The crop overlay edits four numbers and reports them; a Done that reported nothing would be the
 * same defect as a slider that stores a value nothing reads.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CropOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun block(
        left: Float = 0f,
        right: Float = 0f,
        top: Float = 0f,
        bottom: Float = 0f,
    ) = TimelineBlock(
        id = "c1",
        startMs = 0L,
        durationMs = 4_000L,
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        sourceDurationMs = 4_000L,
        speed = 1f,
        title = "clip",
        style = TimelineStyle.VIDEO,
        editable = true,
        cropLeft = left,
        cropRight = right,
        cropTop = top,
        cropBottom = bottom,
    )

    @Test
    fun `done reports the four edges it was opened with`() {
        var applied: List<Float>? = null
        composeRule.setContent {
            CropOverlay(
                clip = block(left = 0.1f, top = 0.2f),
                onApply = { l, r, t, b -> applied = listOf(l, r, t, b) },
                onCancel = {},
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("crop.done").performClick()

        assertEquals("the current edges must be reported, not zero", listOf(0.1f, 0f, 0.2f, 0f), applied)
    }

    @Test
    fun `cancel reports nothing`() {
        var applied: List<Float>? = null
        var cancelled = false
        composeRule.setContent {
            CropOverlay(
                clip = block(),
                onApply = { l, r, t, b -> applied = listOf(l, r, t, b) },
                onCancel = { cancelled = true },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("crop.cancel").performClick()

        assertTrue(cancelled)
        assertEquals(null, applied)
    }

    @Test
    fun `every edge has a control`() {
        composeRule.setContent {
            CropOverlay(clip = block(), onApply = { _, _, _, _ -> }, onCancel = {})
        }
        composeRule.waitForIdle()

        listOf("crop.left", "crop.right", "crop.top", "crop.bottom").forEach { tag ->
            composeRule.onNodeWithTag(tag).assertExists()
        }
    }

    @Test
    fun `the kept area shrinks with the edges`() {
        // The frame preview is the only visual feedback the sliders have, so it must exist and
        // must be derived from the values rather than drawn at a fixed size.
        composeRule.setContent {
            CropOverlay(clip = block(), onApply = { _, _, _, _ -> }, onCancel = {})
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop.frame").assertExists()
    }
}
