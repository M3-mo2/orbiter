package com.orbiter.core.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import com.orbiter.core.model.Clip
import java.io.File

/**
 * The result of turning the editor model into a Media3 [Composition].
 *
 * [problems] holds one human-readable line per clip that was left out, so the editor can
 * tell the user instead of silently dropping media.
 */
data class CompositionBuildResult(
    val composition: Composition,
    val durationMs: Long,
    val problems: List<String>,
)

/**
 * Builds the playback composition from the timeline model.
 *
 * The factory never owns a player; it only turns [Clip]s into the ordered Media3 objects
 * that a [CompositionPlayer] consumes. Kept separate from the GL side of `:core:media`.
 */
@OptIn(UnstableApi::class)
class TimelineCompositionFactory(private val applicationContext: Context? = null) {

    /** A pure model-to-Media3 conversion. Use [buildWithReport] when errors matter. */
    fun build(clips: List<Clip>): Composition = buildWithReport(clips).composition

    fun buildWithReport(clips: List<Clip>): CompositionBuildResult {
        val problems = mutableListOf<String>()
        val sequence = EditedMediaItemSequence.Builder(emptyList<EditedMediaItem>())
        var cursorMs = 0L
        var added = 0

        clips.sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.trackIndex })
            .forEach { clip ->
                val label = clip.sourceUri.substringAfterLast('/').ifBlank { clip.id }
                val startMs = clip.startMs.coerceAtLeast(0L)
                val trimStartMs = clip.trimStartMs.coerceAtLeast(0L)
                val trimEndMs = clip.trimEndMs.coerceAtLeast(0L)
                if (trimEndMs - trimStartMs < Clip.MIN_TRIM_MS) {
                    problems += "Skipped $label: trim is shorter than ${Clip.MIN_TRIM_MS} ms"
                    return@forEach
                }
                if (!canRead(clip.sourceUri)) {
                    problems += "Skipped $label: the source cannot be read"
                    return@forEach
                }

                // Media3 1.5 has a real gap primitive on the sequence builder. It renders
                // black for the hole and is created by the library, so there is no temporary
                // file to generate or cache.
                if (startMs > cursorMs) {
                    sequence.addGap((startMs - cursorMs) * 1_000L)
                    cursorMs = startMs
                }

                val mediaItem = MediaItem.Builder()
                    .setUri(clip.sourceUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                            .setEndPositionMs(trimEndMs)
                            .build(),
                    )
                    .build()
                sequence.addItem(EditedMediaItem.Builder(mediaItem).build())
                added++
                cursorMs = maxOf(cursorMs, startMs + clip.timelineDurationMs.coerceAtLeast(0L))
            }

        if (added == 0) {
            // A composition needs at least one item. A one-millisecond gap keeps the
            // empty editor showing black instead of throwing.
            sequence.addGap(EMPTY_GAP_US)
            cursorMs = EMPTY_GAP_US / 1_000L
        }

        val composition = Composition.Builder(listOf(sequence.build())).build()
        return CompositionBuildResult(
            composition = composition,
            durationMs = cursorMs,
            problems = problems,
        )
    }

    /**
     * Plain [ExoPlayer] with preview-friendly audio behaviour. Composition playback uses
     * [previewCompositionPlayer], because a [Composition] is consumed by [CompositionPlayer]
     * in Media3 1.5.x, not by [ExoPlayer] directly.
     */
    fun previewPlayer(context: Context): ExoPlayer = ExoPlayer.Builder(context)
        .setHandleAudioBecomingNoisy(false)
        .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus= */ false)
        .build()

    fun previewCompositionPlayer(context: Context): CompositionPlayer =
        CompositionPlayer.Builder(context).build()

    private fun canRead(sourceUri: String): Boolean {
        if (sourceUri.isBlank()) return false
        val context = applicationContext ?: return true
        return try {
            val uri = Uri.parse(sourceUri)
            when (uri.scheme?.lowercase()) {
                "content", "android.resource" ->
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                "file" -> uri.path?.let { File(it).canRead() } ?: false
                null -> File(sourceUri).canRead()
                // Remote or unknown schemes are left for the player to report.
                else -> true
            }
        } catch (_: Exception) {
            false
        }
    }

    private companion object {
        const val EMPTY_GAP_US = 1_000L
    }
}
