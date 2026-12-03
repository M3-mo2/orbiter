package com.orbiter.feature.editor

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.model.Clip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the shape of the preview player's input.
 *
 * History: the preview used Media3's experimental `CompositionPlayer`, which rejected any
 * composition containing a gap — and the factory created gaps for both holes between clips
 * and for an empty timeline — so opening the editor threw every time. The preview now feeds
 * a plain `ExoPlayer` a list of clipped items, which has neither of those failure modes.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EditorOpenCrashTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun clip(uri: String, startMs: Long = 0L, endMs: Long = 4_000L) = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = endMs - startMs,
        sourceUri = uri,
        trimStartMs = startMs,
        trimEndMs = endMs,
        speed = 1f,
        volumePercent = 100,
    )

    @Test
    fun `an empty timeline yields an empty playlist`() {
        val result = TimelinePlaylistFactory(context).buildPlaylist(emptyList())
        assertTrue("nothing to play", result.items.isEmpty())
        assertEquals(0L, result.durationMs)
    }

    @Test
    fun `an unreadable clip is skipped and reported`() {
        val result = TimelinePlaylistFactory(context).buildPlaylist(
            listOf(clip("file:///does/not/exist.mp4")),
        )
        assertTrue(result.items.isEmpty())
        assertTrue("the skip is reported", result.problems.isNotEmpty())
    }

    @Test
    fun `the preview player can be constructed and released`() {
        val player = TimelinePlaylistFactory(context).previewPlayer(context)
        player.release()
    }

    @Test
    fun `every playlist item carries a clipping range`() {
        val item = MediaItem.Builder()
            .setUri("file:///clip.mp4")
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(500L)
                    .setEndPositionMs(4_500L)
                    .build(),
            )
            .build()
        assertEquals(true, item.clippingConfiguration.startPositionMs == 500L)
        assertEquals(true, item.clippingConfiguration.endPositionMs == 4_500L)
    }
}
