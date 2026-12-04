package com.orbiter.core.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.ImageFit
import java.io.File

/**
 * The result of turning the editor model into a Media3 [Composition].
 *
 * [problems] holds one human-readable line per clip that was left out, so the editor can
 * tell the user instead of silently dropping media.
 */
data class PlaylistBuildResult(
    /** Clipped items in timeline order. Empty when nothing is playable. */
    val items: List<MediaItem>,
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
class TimelinePlaylistFactory(private val applicationContext: Context? = null) {

    /** A pure model-to-Media3 conversion. Use [buildWithReport] when errors matter. */
    /** A pure model-to-playlist conversion. Use [buildPlaylist] when problems matter. */
    fun items(clips: List<Clip>): List<MediaItem> = buildPlaylist(clips).items

    /**
     * Turns the timeline into a list of clipped [MediaItem]s in playback order.
     *
     * A gap between clips is not represented: ExoPlayer plays the items back to back. The
     * reference app does the same for a first pass, and it keeps every item's duration
     * known, which is what the player needs in order to seek. ExoPlayer 1.5.1 has no
     * overlapping playlist items and [MediaItem.Builder] has no effects setter, so a
     * transition's duration is carried in [ClipAudioInfo] instead of faking an overlap.
     */
    fun buildPlaylist(clips: List<Clip>): PlaylistBuildResult {
        val problems = mutableListOf<String>()
        val items = mutableListOf<MediaItem>()
        var durationMs = 0L

        clips.sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.trackIndex })
            .forEach { clip ->
                val label = clip.sourceUri.substringAfterLast('/').ifBlank { clip.id }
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

                items += applyPreviewEffects(
                    MediaItem.Builder()
                        .setMediaId(clip.id)
                        .setUri(clip.sourceUri)
                        .setTag(clip.toClipAudioInfo())
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimStartMs)
                                .setEndPositionMs(trimEndMs)
                                .build(),
                        )
                        .build(),
                    clip,
                )
                durationMs += clip.timelineDurationMs.coerceAtLeast(0L)
            }

        return PlaylistBuildResult(
            items = items,
            durationMs = durationMs,
            problems = problems,
        )
    }

    /**
     * Plain [ExoPlayer] with preview-friendly audio behaviour. Composition playback uses
     * [previewCompositionPlayer], because a [Composition] is consumed by [CompositionPlayer]
     * in Media3 1.5.x, not by [ExoPlayer] directly.
     */
    fun previewPlayer(
        context: Context,
        gainProcessor: GainAudioProcessor = GainAudioProcessor(),
        aspectRatio: AspectRatio? = null,
        imageFit: ImageFit = ImageFit.FIT,
    ): ExoPlayer {
        val player = ExoPlayer.Builder(context)
            .setRenderersFactory(GainRenderersFactory(context, gainProcessor))
            .setHandleAudioBecomingNoisy(false)
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus= */ false)
            .build()
        if (aspectRatio != null) {
            player.setVideoEffects(previewVideoEffects(aspectRatio, imageFit))
        }
        // ExoPlayer has no per-item playback rate. The factory installs the rate for the
        // clip that is current, so the preview occupies the same timeline length as the
        // clip's model duration and the exported file.
        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    applyClipSpeed(player, mediaItem)
                }

                override fun onEvents(player: Player, events: Player.Events) {
                    applyClipSpeed(player, player.currentMediaItem)
                }
            },
        )
        return player
    }

    private fun applyClipSpeed(player: Player, mediaItem: MediaItem?) {
        val info = mediaItem?.localConfiguration?.tag as? ClipAudioInfo
        val speed = (info?.speed ?: 1f).coerceAtLeast(Clip.MIN_SPEED)
        if (player.playbackParameters.speed != speed) {
            player.setPlaybackSpeed(speed)
        }
    }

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
    }
}

/**
 * The presentation effect the preview player uses for a project. It is the same
 * [presentationFor] the exporter puts on the composition, so the phone and the file cannot
 * disagree about whether the project letterboxes or crops.
 */
internal fun previewVideoEffects(
    aspectRatio: AspectRatio,
    imageFit: ImageFit,
): List<Effect> = listOf(presentationFor(aspectRatio, imageFit))
