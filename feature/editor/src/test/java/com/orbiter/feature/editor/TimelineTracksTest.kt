package com.orbiter.feature.editor

import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.LayerTransform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTracksTest {

    private fun clip(id: String, trackIndex: Int, startMs: Long = 0L): Clip = Clip(
        id = id,
        projectId = "p",
        trackIndex = trackIndex,
        startMs = startMs,
        durationMs = 4_000L,
        sourceUri = "file:///$id.mp4",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = 100,
    )

    private fun layer(id: String, kind: LayerKind, startMs: Long): Layer = Layer(
        id = id,
        clipId = "c1",
        kind = kind,
        transform = LayerTransform(),
        zIndex = 0,
        startMs = startMs,
        endMs = startMs + 2_000L,
    )

    @Test
    fun `video then audio then one row per overlay layer ordered by start`() {
        val tracks = listOf(
            clip("video", trackIndex = 0),
            clip("audio", trackIndex = 1),
        ).toTimelineTracks(
            layers = listOf(
                layer("late", LayerKind.STICKER, startMs = 3_000L),
                layer("early", LayerKind.TEXT, startMs = 1_000L),
            ),
        )

        assertEquals(4, tracks.size)
        assertEquals(TimelineStyle.VIDEO, tracks[0].style)
        assertEquals(TimelineStyle.AUDIO, tracks[1].style)
        assertEquals("layer-early", tracks[2].key)
        assertEquals("layer-late", tracks[3].key)
        assertEquals(TimelineStyle.TEXT, tracks[2].style)
        assertEquals(TimelineStyle.STICKER, tracks[3].style)
    }

    @Test
    fun `layer blocks are editable and marked as layers`() {
        val tracks = listOf(clip("video", trackIndex = 0)).toTimelineTracks(
            layers = listOf(layer("text", LayerKind.TEXT, startMs = 0L)),
        )
        val block = tracks.last().blocks.single()

        assertTrue(block.editable)
        assertTrue(block.isLayer)
        assertEquals("text", block.id)
    }
}
