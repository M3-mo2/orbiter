@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.SpeedChangeEffect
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
class SpeedEffectsTest {

    @Test
    fun `a two times clip occupies half its source on the timeline`() {
        val clip = clip(speed = 2f)

        assertEquals(4_000L, clip.trimEndMs - clip.trimStartMs)
        assertEquals(2_000L, clip.timelineDurationMs)
    }

    @Test
    fun `a half speed clip occupies double its source on the timeline`() {
        val clip = clip(speed = 0.5f)

        assertEquals(4_000L, clip.trimEndMs - clip.trimStartMs)
        assertEquals(8_000L, clip.timelineDurationMs)
    }

    @Test
    fun `the preview playlist uses the timeline duration and carries the speed`() {
        val clip = clip(speed = 2f)

        val result = TimelinePlaylistFactory().buildPlaylist(listOf(clip))

        assertEquals(clip.timelineDurationMs, result.durationMs)
        val info = result.items.single().localConfiguration?.tag as ClipAudioInfo
        assertEquals(2f, info.speed, 0f)
    }

    @Test
    fun `the export item carries a speed effect that halves its presentation duration`() {
        val clip = clip(speed = 2f)
        val item = exportItem(clip)

        assertTrue(item.effects.videoEffects.any { it is SpeedChangeEffect })
        assertTrue(item.effects.audioProcessors.any { it is SonicAudioProcessor })
        assertEquals(
            clip.timelineDurationMs * 1_000L,
            presentationDurationUs(item, sourceDurationUs(clip)),
        )
    }

    @Test
    fun `the export item carries a speed effect that doubles its presentation duration`() {
        val clip = clip(speed = 0.5f)
        val item = exportItem(clip)

        assertTrue(item.effects.videoEffects.any { it is SpeedChangeEffect })
        assertTrue(item.effects.audioProcessors.any { it is SonicAudioProcessor })
        assertEquals(
            clip.timelineDurationMs * 1_000L,
            presentationDurationUs(item, sourceDurationUs(clip)),
        )
    }

    private fun exportItem(clip: Clip) = buildExportComposition(
        clips = listOf(clip),
        layers = emptyList(),
        aspectRatio = AspectRatio.RATIO_16_9,
    ).composition.sequences.first().editedMediaItems.first()

    private fun sourceDurationUs(clip: Clip): Long =
        (clip.trimEndMs - clip.trimStartMs) * 1_000L

    private fun presentationDurationUs(
        item: androidx.media3.transformer.EditedMediaItem,
        sourceUs: Long,
    ): Long = item.effects.videoEffects.fold(sourceUs) { durationUs, effect ->
        effect.getDurationAfterEffectApplied(durationUs)
    }

    private fun clip(speed: Float): Clip = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "file:///tmp/source.mp4",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = speed,
        volumePercent = 100,
    )
}
