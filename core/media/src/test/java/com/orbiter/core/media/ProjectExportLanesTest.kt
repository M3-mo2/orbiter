@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.LayerTransform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProjectExportLanesTest {

    private fun clip(
        id: String,
        startMs: Long,
        durationMs: Long = 4_000L,
        trackIndex: Int = 0,
    ): Clip = Clip(
        id = id,
        projectId = "p1",
        trackIndex = trackIndex,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "file:///tmp/$id.mp4",
        trimStartMs = 0L,
        trimEndMs = durationMs,
        speed = 1f,
        volumePercent = 100,
    )

    private fun textLayer(
        id: String = "t1",
        startMs: Long = 0L,
        endMs: Long = 4_000L,
    ): Layer = Layer(
        id = id,
        kind = LayerKind.TEXT,
        transform = LayerTransform(),
        zIndex = 1,
        startMs = startMs,
        endMs = endMs,
        projectId = "p1",
        text = "Hello",
    )

    private fun nonGapItems(sequence: androidx.media3.transformer.EditedMediaItemSequence) =
        sequence.editedMediaItems.filter { it.mediaItem.localConfiguration != null }

    private fun gapItems(sequence: androidx.media3.transformer.EditedMediaItemSequence) =
        sequence.editedMediaItems.filter { it.mediaItem.localConfiguration == null }

    private fun sequenceDurationsMs(
        plan: ExportCompositionPlan,
        count: Int,
    ): List<Long> = plan.composition.sequences.take(count).map { sequence ->
        nonGapItems(sequence).sumOf { item ->
            val clipping = item.mediaItem.clippingConfiguration
            clipping.endPositionMs - clipping.startPositionMs
        }
    }

    @Test
    fun `two overlapping clips produce two sequences and both durations stay in the plan`() {
        val plan = buildExportComposition(
            clips = listOf(
                clip("a", startMs = 0L, durationMs = 3_000L),
                clip("b", startMs = 2_000L, durationMs = 4_000L),
            ),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )

        assertEquals(2, plan.composition.sequences.size)
        assertEquals(listOf("a"), plan.videoLanes[0].map { it.id })
        assertEquals(listOf("b"), plan.videoLanes[1].map { it.id })
        assertEquals(listOf(3_000L, 4_000L), sequenceDurationsMs(plan, 2))
    }

    @Test
    fun `three clips where two share a lane produce two sequences and two items`() {
        val plan = buildExportComposition(
            clips = listOf(
                clip("a", startMs = 0L),
                clip("b", startMs = 2_000L),
                clip("c", startMs = 5_000L),
            ),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )

        assertEquals(2, plan.composition.sequences.size)
        assertEquals(listOf("a", "c"), plan.videoLanes[0].map { it.id })
        assertEquals(listOf("b"), plan.videoLanes[1].map { it.id })
        assertEquals(2, nonGapItems(plan.composition.sequences[0]).size)
        assertEquals(1, nonGapItems(plan.composition.sequences[1]).size)
    }

    @Test
    fun `a lane with a gap does not throw and keeps the gap`() {
        val plan = buildExportComposition(
            clips = listOf(
                clip("a", startMs = 0L, durationMs = 2_000L),
                clip("b", startMs = 4_000L, durationMs = 2_000L),
            ),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )

        assertEquals(1, plan.composition.sequences.size)
        assertEquals(2, nonGapItems(plan.composition.sequences.single()).size)
        assertEquals(1, gapItems(plan.composition.sequences.single()).size)
    }

    @Test
    fun `a project with no layers keeps the old single-lane shape`() {
        val plan = buildExportComposition(
            clips = listOf(clip("a", startMs = 0L)),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )

        assertEquals(1, plan.composition.sequences.size)
        assertEquals(1, nonGapItems(plan.composition.sequences.single()).size)
        assertTrue(plan.overlayLayerIds.isEmpty())
        assertTrue(plan.droppedLayers.isEmpty())
    }

    @Test
    fun `a text layer is either an overlay sequence or named as dropped`() {
        val layer = textLayer()
        val reported = buildExportComposition(
            clips = listOf(clip("a", startMs = 0L)),
            layers = listOf(layer),
            aspectRatio = AspectRatio.RATIO_16_9,
        )
        assertTrue(
            reported.droppedLayers.any { it.contains(layer.id) },
        )

        val drawn = buildExportComposition(
            clips = listOf(clip("a", startMs = 0L)),
            layers = listOf(layer),
            aspectRatio = AspectRatio.RATIO_16_9,
            layerRenderer = LayerImageRenderer { layer, frame ->
                RenderedLayer(
                    // The frame is part of the file name: a motion renders several stills of the
                    // same layer, and they must not overwrite each other.
                    imageUri = "file:///tmp/layer-${layer.id}-${frame.alpha}.png",
                    width = 1920,
                    height = 1080,
                )
            },
        )
        assertEquals(listOf(layer.id), drawn.overlayLayerIds)
        assertTrue(drawn.droppedLayers.isEmpty())
        assertEquals(2, drawn.composition.sequences.size)
        assertEquals(1, nonGapItems(drawn.composition.sequences[1]).size)
    }

    @Test
    fun `the core lane rule matches the editor on the five pinned cases`() {
        val overlapping = listOf(clip("a", 0L), clip("b", 2_000L))
        assertEquals(
            listOf(listOf("a"), listOf("b")),
            overlapping.videoLanes().map { lane -> lane.map { it.id } },
        )

        val adjacent = listOf(clip("a", 0L), clip("b", 4_000L))
        assertEquals(
            listOf(listOf("a", "b")),
            adjacent.videoLanes().map { lane -> lane.map { it.id } },
        )

        assertTrue(emptyList<Clip>().videoLanes().isEmpty())

        val fourWay = listOf("a", "b", "c", "d")
            .mapIndexed { index, id -> clip(id, index * 1_000L) }
        assertEquals(
            listOf(listOf("a"), listOf("b"), listOf("c"), listOf("d")),
            fourWay.videoLanes().map { lane -> lane.map { it.id } },
        )

        val ordered = listOf(clip("a", 0L), clip("b", 2_000L), clip("c", 5_000L))
        assertEquals(
            ordered.videoLanes().map { lane -> lane.map { it.id } },
            ordered.reversed().videoLanes().map { lane -> lane.map { it.id } },
        )
    }
}
