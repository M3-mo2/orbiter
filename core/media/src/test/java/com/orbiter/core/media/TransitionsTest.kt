@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.util.Size
import androidx.media3.effect.AlphaScale
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TransitionsTest {

    @Test
    fun `the marker width follows the transition duration`() {
        val pixelsPerSecond = 40f

        assertEquals(0f, transitionMarkerWidthPx(0L, pixelsPerSecond), 0.001f)
        assertEquals(20f, transitionMarkerWidthPx(500L, pixelsPerSecond), 0.001f)
        assertEquals(40f, transitionMarkerWidthPx(1_000L, pixelsPerSecond), 0.001f)
        assertEquals(60f, transitionMarkerWidthPx(1_500L, pixelsPerSecond), 0.001f)
    }

    @Test
    fun `a marker is centred on the boundary and has zero width at zero duration`() {
        val zero = transitionMarkerRangePx(100f, durationMs = 0L, pixelsPerSecond = 40f)
        assertEquals(0f, zero.endInclusive - zero.start)

        val range = transitionMarkerRangePx(100f, durationMs = 500L, pixelsPerSecond = 40f)
        assertEquals(90f, range.start, 0.001f)
        assertEquals(110f, range.endInclusive, 0.001f)
    }

    @Test
    fun `the preview playlist keeps the clips butt-joined because ExoPlayer has no overlap`() {
        val first = clip("a", startMs = 0L, durationMs = 4_000L, transitionDurationMs = 500L)
        val second = clip("b", startMs = 4_000L, durationMs = 4_000L)

        val result = TimelinePlaylistFactory().buildPlaylist(listOf(first, second))

        assertEquals(2, result.items.size)
        val firstInfo = result.items[0].localConfiguration?.tag as ClipAudioInfo
        val secondInfo = result.items[1].localConfiguration?.tag as ClipAudioInfo
        assertEquals(0L, firstInfo.startMs)
        assertEquals(4_000L, secondInfo.startMs)
        assertEquals(500L, firstInfo.transitionDurationMs)
        assertNotNull(result.items[0].clippingConfiguration)
    }

    @Test
    fun `a 500 ms crossfade produces two sequences and ramps the incoming alpha`() {
        val first = clip("a", startMs = 0L, durationMs = 500L, transitionDurationMs = 500L)
        val second = clip("b", startMs = 500L, durationMs = 500L)

        val plan = buildExportComposition(
            clips = listOf(first, second),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )

        assertEquals(2, plan.composition.sequences.size)
        val settings = plan.composition.videoCompositorSettings
        settings.getOutputSize(listOf(Size(1280, 720), Size(1280, 720)))

        assertEquals(0f, settings.getOverlaySettings(1, 0L).alphaScale, 0.001f)
        assertEquals(0.5f, settings.getOverlaySettings(1, 250_000L).alphaScale, 0.001f)
        assertEquals(1f, settings.getOverlaySettings(1, 500_000L).alphaScale, 0.001f)
        // Outside the transition window the incoming input is transparent before it and
        // fully opaque after it.
        assertEquals(0f, settings.getOverlaySettings(1, -1L).alphaScale, 0.001f)
        assertEquals(1f, settings.getOverlaySettings(1, 600_000L).alphaScale, 0.001f)
        // The outgoing input stays visible throughout the crossfade.
        assertEquals(1f, settings.getOverlaySettings(0, 0L).alphaScale, 0.001f)
        assertEquals(1f, settings.getOverlaySettings(0, 250_000L).alphaScale, 0.001f)
        assertEquals(1f, settings.getOverlaySettings(0, 500_000L).alphaScale, 0.001f)

        val items = plan.composition.sequences.flatMap { it.editedMediaItems }
            .filter { it.mediaItem.localConfiguration != null }
        assertEquals(listOf("a", "b"), items.map { it.mediaItem.mediaId })
        assertTrue(items.flatMap { it.effects.videoEffects }.none { it is AlphaScale })
    }

    @Test
    fun `a slide ramps the incoming frame anchor across the window`() {
        val first = clip(
            "a",
            startMs = 0L,
            durationMs = 500L,
            transitionDurationMs = 500L,
            transitionType = TransitionType.SLIDE_LEFT,
        )
        val second = clip("b", startMs = 500L, durationMs = 500L)

        val plan = buildExportComposition(
            clips = listOf(first, second),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
        )
        val settings = plan.composition.videoCompositorSettings
        settings.getOutputSize(listOf(Size(1280, 720), Size(1280, 720)))

        assertEquals(1f, settings.getOverlaySettings(1, 0L).overlayFrameAnchor.first, 0.001f)
        assertEquals(0.5f, settings.getOverlaySettings(1, 250_000L).overlayFrameAnchor.first, 0.001f)
        assertEquals(0f, settings.getOverlaySettings(1, 500_000L).overlayFrameAnchor.first, 0.001f)
        assertEquals(1f, settings.getOverlaySettings(1, 250_000L).alphaScale, 0.001f)
    }

    private fun clip(
        id: String,
        startMs: Long,
        durationMs: Long,
        transitionDurationMs: Long = 0L,
        transitionType: TransitionType = TransitionType.CROSSFADE,
    ): Clip = Clip(
        id = id,
        projectId = "p1",
        trackIndex = 0,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "file:///tmp/$id.mp4",
        trimStartMs = 0L,
        trimEndMs = durationMs,
        speed = 1f,
        volumePercent = 100,
        transition = if (transitionDurationMs > 0L) transitionType else null,
        transitionDurationMs = transitionDurationMs,
    )
}
