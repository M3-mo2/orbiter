package com.orbiter.feature.editor

import androidx.compose.ui.unit.dp
import com.orbiter.core.ui.timeline.TimelineTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A lane is as tall as the reference says it is, and that is not one number.
 *
 * `dimens.xml` declares two: `timeline_clip_item_height` **56dip** for clips and
 * `timeline_layer_item_height` **36dip** for layers. This app used 36dip for both, so every video
 * lane was a thin bar and the timeline read as a wireframe next to the reference's.
 *
 * The lane follows the tallest thing in it rather than its position, because a clip can be dragged
 * onto a layer lane and the row has to grow to hold it.
 */
class TimelineRowHeightTest {

    private fun block(id: String, isLayer: Boolean) = TimelineBlock(
        id = id,
        startMs = 0L,
        durationMs = 1_000L,
        trimStartMs = 0L,
        trimEndMs = 1_000L,
        sourceDurationMs = 1_000L,
        speed = 1f,
        title = id,
        style = if (isLayer) TimelineStyle.TEXT else TimelineStyle.VIDEO,
        isLayer = isLayer,
        editable = true,
    )

    private fun track(vararg blocks: TimelineBlock) =
        TimelineTrack(key = "t", style = TimelineStyle.VIDEO, blocks = blocks.toList())

    @Test
    fun `a clip lane is the reference's fifty six dip`() {
        assertEquals(56.dp, TimelineTokens.clipRowHeight)
        assertEquals(56.dp, track(block("a", isLayer = false)).rowHeightDp())
    }

    @Test
    fun `a layer lane is the reference's thirty six dip`() {
        assertEquals(36.dp, TimelineTokens.layerRowHeight)
        assertEquals(36.dp, track(block("l", isLayer = true)).rowHeightDp())
    }

    @Test
    fun `the two heights are not the same number`() {
        // This is the whole defect: one constant served both lanes.
        assertTrue(
            "clips and layers must differ, the reference declares two dimens",
            TimelineTokens.clipRowHeight != TimelineTokens.layerRowHeight,
        )
    }

    @Test
    fun `a lane holding both kinds takes the taller height`() {
        val mixed = track(block("l", isLayer = true), block("c", isLayer = false))
        assertEquals(
            "a clip dragged onto a layer lane must not be squashed to 36dip",
            TimelineTokens.clipRowHeight,
            mixed.rowHeightDp(),
        )
    }

    @Test
    fun `an empty lane is the layer height`() {
        assertEquals(TimelineTokens.layerRowHeight, track().rowHeightDp())
    }

    @Test
    fun `every style maps to one of the two heights`() {
        TimelineStyle.entries.forEach { style ->
            val t = TimelineTrack(
                key = "t",
                style = style,
                blocks = listOf(block("b", isLayer = style.isLayerStyle())),
            )
            val height = t.rowHeightDp()
            assertTrue(
                "$style produced $height, which is neither lane height",
                height == TimelineTokens.clipRowHeight || height == TimelineTokens.layerRowHeight,
            )
        }
    }
}
