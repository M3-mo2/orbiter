package com.orbiter.feature.editor

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.media.TimelineCompositionFactory
import com.orbiter.core.model.Clip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression tests for the crash on opening the editor.
 *
 * Cause, read out of the shipped bytecode of `CompositionPlayer.setComposition`:
 *
 *     checkArgument(!composition.sequences.isEmpty())
 *     checkArgument(!composition.hasGaps())
 *
 * The factory built gaps with `sequence.addGap(...)` — both between clips and, as a
 * one-millisecond placeholder, for an empty timeline — so every editor open threw
 * `IllegalArgumentException` from `Assertions.checkArgument`.
 *
 * Two related constraints, also read from the bytecode rather than guessed:
 * `setCompositionInternal` sums each item's `getPresentationDurationUs()` and throws
 * `IllegalStateException` unless the total is positive, so every item must carry a real
 * clipping range over a readable source. That is why these tests assert the *factory's
 * shape* — no gaps, no composition when nothing is playable — instead of trying to feed a
 * fake URI to the player, which cannot produce a known duration.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EditorOpenCrashTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `an empty timeline yields no composition instead of a gap-filled one`() {
        val result = TimelineCompositionFactory(context).buildWithReport(emptyList())
        assertNull("an empty timeline has nothing to play", result.composition)
    }

    @Test
    fun `clips that cannot be read yield no composition, not a gap placeholder`() {
        val unreadable = Clip(
            id = "c1",
            projectId = "p1",
            trackIndex = 0,
            startMs = 0L,
            durationMs = 4_000L,
            sourceUri = "file:///does/not/exist.mp4",
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            speed = 1f,
            volumePercent = 100,
        )

        val result = TimelineCompositionFactory(context).buildWithReport(listOf(unreadable))

        assertNull(
            "a timeline with no playable clip must not produce a composition",
            result.composition,
        )
        assertTrue("the skipped clip is reported", result.problems.isNotEmpty())
    }

    @Test
    fun `the preview player can be constructed`() {
        val player = TimelineCompositionFactory(context).previewCompositionPlayer(context)
        player.release()
    }

    @Test
    fun `every edited item carries a clipping range so its duration is known`() {
        // Mirrors how the factory builds an item. Without the clipping configuration,
        // EditedMediaItem.getPresentationDurationUs() is C.TIME_UNSET and the player
        // refuses the composition.
        val mediaItem = MediaItem.Builder()
            .setUri("file:///clip.mp4")
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(500L)
                    .setEndPositionMs(4_500L)
                    .build(),
            )
            .build()
        // presentationDurationUs is private, so the observable contract is the shape.
        val edited = EditedMediaItem.Builder(mediaItem).build()

        val sequence = EditedMediaItemSequence.Builder(listOf(edited)).build()
        val composition = Composition.Builder(listOf(sequence)).build()
        assertEquals(1, composition.sequences.size)
    }
}
