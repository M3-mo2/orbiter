@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.audio.AudioProcessor
import androidx.media3.effect.AlphaScale
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProjectExportEffectsTest {

    @Test
    fun `a clip at default settings attaches no audio or video effects`() {
        val item = exportItem(clip())

        assertTrue(item.effects.audioProcessors.isEmpty())
        assertTrue(item.effects.videoEffects.isEmpty())
    }

    @Test
    fun `volume 50 percent yields a gain processor and volume 100 yields none`() {
        val fifty = processors(clip(volumePercent = 50)).filterIsInstance<GainProcessor>()
        assertEquals(1, fifty.size)
        assertEquals(0.5f, fifty.single().baseGain, 0.0001f)

        val default = processors(clip(volumePercent = 100))
        assertTrue(default.isEmpty())
    }

    @Test
    fun `a 500 ms fade in yields a 500 ms ramp shaped by AudioFade`() {
        val processor = processors(clip(fadeInMs = 500L))
            .filterIsInstance<GainProcessor>()
            .single()

        assertEquals(500L, processor.fadeInMs)
        assertEquals(0f, processor.gainAt(0L), 0.0001f)
        assertEquals(0.5f, processor.gainAt(250L), 0.0001f)
        assertEquals(1f, processor.gainAt(500L), 0.0001f)
    }

    @Test
    fun `opacity below one uses the media3 alpha scale effect`() {
        val item = exportItem(clip(opacity = 0.5f))

        assertEquals(1, item.effects.videoEffects.count { it is AlphaScale })
        assertTrue(exportItem(clip(opacity = 1f)).effects.videoEffects.isEmpty())
    }

    private fun processors(clip: Clip): List<AudioProcessor> =
        exportItem(clip).effects.audioProcessors

    private fun exportItem(clip: Clip) = buildExportComposition(
        clips = listOf(clip),
        layers = emptyList(),
        aspectRatio = AspectRatio.RATIO_16_9,
    ).composition.sequences.first().editedMediaItems.first()

    private fun clip(
        volumePercent: Int = 100,
        fadeInMs: Long = 0L,
        fadeOutMs: Long = 0L,
        opacity: Float = 1f,
    ): Clip = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "file:///tmp/source.mp4",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = volumePercent,
        fadeInMs = fadeInMs,
        fadeOutMs = fadeOutMs,
        opacity = opacity,
    )
}
