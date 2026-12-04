@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import androidx.compose.ui.unit.Dp

import androidx.media3.common.MediaItem
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.TransitionSpec
import com.orbiter.core.model.TransitionType
import com.orbiter.core.ui.timeline.TimelineTokens

/** The visual family of a block on the timeline. */
enum class TimelineStyle {
    VIDEO,
    AUDIO,
    AUDIO_MUSIC,
    AUDIO_VOICE,
    AUDIO_OTHER,
    TEXT,
    STICKER,
    HANDWRITING,
    IMAGE,
    EFFECT,
    GROUP,
}

/** A clip or layer rendered as a block in one timeline track. */
data class TimelineBlock(
    val id: String,
    val startMs: Long,
    val durationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val sourceDurationMs: Long,
    val speed: Float,
    val title: String,
    val style: TimelineStyle,
    val editable: Boolean,
    val sourceUri: String = "",
    val volumePercent: Int = 100,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false,
    val effect: EffectSpec? = null,
    val blend: BlendMode = BlendMode.NORMAL,
    val opacity: Float = 1f,
    val transition: TransitionType? = null,
    val transitionDurationMs: Long = 0L,
    val isLayer: Boolean = false,
    val layerText: String = "",
    val layerColorArgb: Int = 0xFFFFFFFF.toInt(),
    val layerFontSizeSp: Float = 32f,
    /** Platform family name for a text layer; empty means the default face. */
    val layerFontFamily: String = "",
    /** Crop as fractions inset from each edge; zero everywhere means uncropped. */
    val cropLeft: Float = 0f,
    val cropRight: Float = 0f,
    val cropTop: Float = 0f,
    val cropBottom: Float = 0f,
    /** The layer opening motion, if any. */
    val layerMotion: com.orbiter.core.model.LayerMotion = com.orbiter.core.model.LayerMotion.NONE,
    val layerStickerShape: String? = null,
    val layerContentUri: String? = null,
    val rotationQuarterTurns: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val colorTint: String? = null,
) {
    val transitionSpec: TransitionSpec?
        get() = if (transitionDurationMs <= 0L) {
            null
        } else {
            TransitionSpec(
                type = transition ?: TransitionType.CROSSFADE,
                durationMs = transitionDurationMs,
            )
        }
}

data class TimelineTrack(
    val key: String,
    val style: TimelineStyle,
    val blocks: List<TimelineBlock>,
)

data class TimelineScrollRequest(
    val generation: Long,
    val toMs: Long,
)

data class PlayerSeekRequest(
    val generation: Long,
    val positionMs: Long,
)

enum class ExportBitrate {
    HIGH,
    LOW,
}

sealed interface ExportSheetState {
    data class Configure(
        val bitrate: ExportBitrate = ExportBitrate.HIGH,
        val estimatedSizeMb: Double = 0.0,
        val isEmpty: Boolean = false,
    ) : ExportSheetState

    data class Running(val fraction: Float) : ExportSheetState
    data class Succeeded(val uri: String) : ExportSheetState
    data class Failed(val reason: String) : ExportSheetState
}

data class EditorUiState(
    val projectId: String = "",
    val projectName: String = "",
    val isLoading: Boolean = true,
    val tracks: List<TimelineTrack> = emptyList(),
    val totalDurationMs: Long = 0L,
    val compositionDurationMs: Long = 0L,
    /** Clipped items in timeline order; empty until a playable clip exists. */
    val playlist: List<MediaItem> = emptyList(),
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val pixelsPerSecond: Float = DEFAULT_PIXELS_PER_SECOND,
    val selectedClipId: String? = null,
    val scrollRequest: TimelineScrollRequest? = null,
    val seekRequest: PlayerSeekRequest? = null,
    val snackbarMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isFullscreen: Boolean = false,
    /** Increments each time a frame capture is requested; the screen flashes the shutter. */
    val captureRequest: Int = 0,
    val aspectRatio: AspectRatio = AspectRatio.RATIO_16_9,
    /** How the project fills its frame; the preview and the file both read it. */
    val imageFit: ImageFit = ImageFit.FIT,
    /** The font browser is a full screen in the reference, not a sheet. */
    val showFontBrowser: Boolean = false,
    /** The reference types a text layer on its own full screen. */
    val showFullScreenInput: Boolean = false,
    /** The crop overlay covers the preview while a clip is being cropped. */
    val showCrop: Boolean = false,
    val exportSheet: ExportSheetState? = null,
) {
    companion object {
        const val MIN_PIXELS_PER_SECOND = 20f
        const val MAX_PIXELS_PER_SECOND = 400f

        /** timeline3_pixelsPerSecond, the default zoom. */
        val DEFAULT_PIXELS_PER_SECOND = TimelineTokens.pixelsPerSecond.value

        const val MIN_TIMELINE_DURATION_MS = 5_000L
        const val SNAP_DP = 8f
    }
}

/**
 * The six primary tools from the reference's editor action bar. The enum order is the
 * on-screen order: Media Browser, Layer, Audio, REC, Camcorder, Camera.
 */
enum class EditorTool(val label: String) {
    MEDIA_BROWSER("Media Browser"),
    LAYER("Layer"),
    AUDIO("Audio"),
    REC("REC"),
    CAMCORDER("Camcorder"),
    CAMERA("Camera"),
}

/** The reference's media browser categories, in the order its tab strip shows them. */
enum class MediaCategory(val label: String) {
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    MUSIC("Music"),
    FOLDERS("Folders"),
    RECORDED("Recorded"),
    SFX("SFX"),
    SONGS("Songs"),
    GENRES("Genres"),
    SHORT_MUSIC("Short Music"),
    THEME_MUSIC("Theme Music"),
}

/**
 * The eleven rows the reference puts in a selected clip's options panel, in its order.
 *
 * [referenceString] is the reference resource that carries the label, not a resource we
 * ship: ORBITER writes its own copy. A non-null [disabledReason] means the row is shown
 * (the reference offers it) but says why it cannot act yet rather than doing nothing.
 */
enum class ClipOption(
    val label: String,
    val referenceString: String,
    val disabledReason: String? = null,
) {
    TRIM_SPLIT("Trim / Split", "help_option_trim_split"),
    SPEED("Speed", "help_option_speed_control"),
    VOLUME("Volume", "help_option_volume"),
    CROP("Crop", "help_option_cropping"),
    ROTATE("Rotate / Mirroring", "help_option_rotate"),
    COLOR("Color", "help_option_color"),
    FILTER("Filter", "help_option_colortint"),
    OPACITY("Opacity", "blending_opacity"),
    FADE("Fade", "expression_fade"),
    LAYER("Layer", "default_menu_layer"),
    // The reference calls this layer animation and puts it beside the layer's style controls:
    // a clip has a transition at its boundary, a layer has a motion at its start.
    ANIMATION("Animation", "help_other_animation"),
    ;

    val isEnabled: Boolean get() = disabledReason == null
}

/** The four ordering moves shared by clips (lanes/tracks) and layers (zIndex). */
enum class LayerMove {
    RAISE,
    LOWER,
    TO_FRONT,
    TO_BACK,
}

sealed interface EditorEvent {
    data class RenameProject(val name: String) : EditorEvent
    data object Undo : EditorEvent
    data object Redo : EditorEvent
    data object Export : EditorEvent
    data class SetExportBitrate(val bitrate: ExportBitrate) : EditorEvent
    data object StartExport : EditorEvent
    data object CancelExport : EditorEvent
    data object DismissExport : EditorEvent
    data object TogglePlayPause : EditorEvent
    data object SkipToStart : EditorEvent
    data object Capture : EditorEvent
    data object ToggleFullscreen : EditorEvent
    data object BeginScrub : EditorEvent
    data object EndScrub : EditorEvent
    data object SplitAtPlayhead : EditorEvent
    data object SnackbarShown : EditorEvent
    data class Seek(val ms: Long, val snapWindowMs: Long = 0L) : EditorEvent
    data class PlaybackTick(val positionMs: Long) : EditorEvent
    data class PlaybackStateChanged(val isPlaying: Boolean) : EditorEvent
    data class CompositionDuration(val durationMs: Long) : EditorEvent
    data object PlaybackEnded : EditorEvent
    data class SelectClip(val clipId: String?) : EditorEvent
    data class AddMedia(val uri: String) : EditorEvent

    /** Inserts a browser selection in the order it was chosen, as one undo step. */
    data class AddMediaBatch(val uris: List<String>) : EditorEvent
    data class AddTextLayer(
        val text: String,
        val colorArgb: Int = 0xFFFFFFFF.toInt(),
        val fontSizeSp: Float = 32f,
    ) : EditorEvent
    data class AddStickerLayer(
        val shape: String,
        val colorArgb: Int = 0xFFFFFFFF.toInt(),
    ) : EditorEvent
    data class AddHandwritingLayer(val contentUri: String) : EditorEvent
    data class AddImageLayer(val uri: String) : EditorEvent
    data class SetLayerText(val layerId: String, val text: String) : EditorEvent
    data class SetLayerColor(val layerId: String, val colorArgb: Int) : EditorEvent
    data class SetLayerDuration(val layerId: String, val durationMs: Long) : EditorEvent
    data class DeleteLayer(val layerId: String) : EditorEvent
    data class TrimClip(
        val clipId: String,
        val startMs: Long,
        val trimStartMs: Long,
        val trimEndMs: Long,
    ) : EditorEvent
    data class MoveClip(
        val clipId: String,
        val newStartMs: Long,
        val newTrackIndex: Int,
    ) : EditorEvent
    data class MoveLayer(
        val layerId: String,
        val newStartMs: Long,
        val newTrackIndex: Int,
    ) : EditorEvent
    data class MoveClipLayer(
        val clipId: String,
        val move: LayerMove,
    ) : EditorEvent
    data class MoveLayerStack(
        val layerId: String,
        val move: LayerMove,
    ) : EditorEvent
    data class DeleteClip(val clipId: String) : EditorEvent
    data class ApplyClipEffect(val clipId: String, val effect: EffectSpec?) : EditorEvent
    data class SetClipBlend(val clipId: String, val blend: BlendMode) : EditorEvent
    data class SetClipOpacity(val clipId: String, val opacity: Float) : EditorEvent
    data class SetClipSpeed(val clipId: String, val speed: Float) : EditorEvent
    data class SetClipDuration(val clipId: String, val durationMs: Long) : EditorEvent
    data class SetClipVolume(val clipId: String, val volumePercent: Int) : EditorEvent
    data class SetClipFadeIn(val clipId: String, val fadeInMs: Long) : EditorEvent
    data class SetClipFadeOut(val clipId: String, val fadeOutMs: Long) : EditorEvent
    data class SetClipMuted(val clipId: String, val isMuted: Boolean) : EditorEvent
    data class SetClipTransitionDuration(
        val clipId: String,
        val durationMs: Long,
    ) : EditorEvent
    data class ApplyTransition(val clipId: String, val transition: TransitionType?) : EditorEvent

    /** Null means the Free crop chip: no fixed output ratio. */
    data class SetAspectRatio(val aspectRatio: AspectRatio?) : EditorEvent
    data class RotateClip(val clipId: String, val quarterTurnsDelta: Int) : EditorEvent
    data class FlipClip(val clipId: String, val horizontal: Boolean) : EditorEvent
    data class SetClipColor(
        val clipId: String,
        val brightness: Int,
        val contrast: Int,
        val saturation: Int,
    ) : EditorEvent
    data class SetClipTint(val clipId: String, val tint: String?) : EditorEvent

    data class Zoom(val pixelsPerSecond: Float) : EditorEvent
    data class ToolPressed(val tool: EditorTool) : EditorEvent
}

/**
 * Places video clips on derived lanes the way a calendar places overlapping meetings.
 *
 * The list is ordered by start then id so the result never depends on input order. A clip
 * takes the first lane whose last clip has already ended (touching counts as free); when
 * every open lane is still busy a new lane is started.
 */
internal fun List<Clip>.videoLanes(): List<List<Clip>> {
    val ordered = filter { it.trackIndex <= 0 }
        .sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.id })
    val lanes = mutableListOf<MutableList<Clip>>()
    val laneEnds = mutableListOf<Long>()
    ordered.forEach { clip ->
        val endMs = clip.startMs + clip.timelineDurationMs
        val laneIndex = laneEnds.indexOfFirst { it <= clip.startMs }
        if (laneIndex >= 0) {
            lanes[laneIndex].add(clip)
            laneEnds[laneIndex] = endMs
        } else {
            lanes.add(mutableListOf(clip))
            laneEnds.add(endMs)
        }
    }
    return lanes
}

internal fun List<Clip>.toTimelineTracks(layers: List<Layer>): List<TimelineTrack> {
    val videoTracks = videoLanes().mapIndexed { laneIndex, lane ->
        TimelineTrack(
            key = "video-$laneIndex",
            style = TimelineStyle.VIDEO,
            blocks = lane.map { it.toTimelineBlock(TimelineStyle.VIDEO) },
        )
    }
    val audioTracks = filter { it.trackIndex > 0 }
        .groupBy { it.trackIndex }
        .toSortedMap()
        .map { (trackIndex, clips) ->
            TimelineTrack(
                key = "audio-$trackIndex",
                style = TimelineStyle.AUDIO,
                blocks = clips.sortedBy { it.startMs }
                    .map { it.toTimelineBlock(it.audioStyle()) },
            )
        }
    val overlayTracks = layers
        .filter { it.endMs > it.startMs }
        .sortedWith(compareBy<Layer> { it.startMs }.thenBy { it.zIndex })
        .map { it.toLayerTrack() }

    return buildList {
        addAll(videoTracks)
        addAll(audioTracks)
        addAll(overlayTracks)
    }
}

internal fun Layer.toLayerTrack(): TimelineTrack {
    val block = TimelineBlock(
        id = id,
        startMs = startMs.coerceAtLeast(0L),
        durationMs = durationMs.coerceAtLeast(0L),
        trimStartMs = startMs.coerceAtLeast(0L),
        trimEndMs = endMs.coerceAtLeast(startMs),
        sourceDurationMs = endMs.coerceAtLeast(startMs),
        speed = 1f,
        title = if (kind == LayerKind.TEXT && text.isNotBlank()) text else kind.label(),
        style = kind.timelineStyle(),
        editable = true,
        isLayer = true,
        layerText = text,
        layerColorArgb = colorArgb,
        layerFontSizeSp = fontSizeSp,
        layerFontFamily = fontFamily.orEmpty(),
        layerMotion = motion,
        layerStickerShape = stickerShape,
        layerContentUri = contentUri,
    )
    return TimelineTrack(key = "layer-$id", style = block.style, blocks = listOf(block))
}

private fun LayerKind.timelineStyle(): TimelineStyle = when (this) {
    LayerKind.TEXT -> TimelineStyle.TEXT
    LayerKind.STICKER -> TimelineStyle.STICKER
    LayerKind.HANDWRITING -> TimelineStyle.HANDWRITING
    LayerKind.IMAGE -> TimelineStyle.IMAGE
}

private fun LayerKind.label(): String = when (this) {
    LayerKind.TEXT -> "Text"
    LayerKind.STICKER -> "Sticker"
    LayerKind.HANDWRITING -> "Handwriting"
    LayerKind.IMAGE -> "Image"
}

private fun Clip.audioStyle(): TimelineStyle {
    val source = sourceUri.lowercase()
    return when {
        source.contains("voice") || source.contains("record") || source.contains("/rec") ->
            TimelineStyle.AUDIO_VOICE
        source.contains("music") || source.contains("audio") -> TimelineStyle.AUDIO_MUSIC
        else -> TimelineStyle.AUDIO_OTHER
    }
}

internal fun Clip.toTimelineBlock(style: TimelineStyle): TimelineBlock = TimelineBlock(
    id = id,
    startMs = startMs.coerceAtLeast(0L),
    durationMs = timelineDurationMs.coerceAtLeast(0L),
    trimStartMs = trimStartMs.coerceAtLeast(0L),
    trimEndMs = trimEndMs.coerceAtLeast(trimStartMs),
    sourceDurationMs = durationMs.coerceAtLeast(1L),
    speed = speed,
    title = sourceUri.substringAfterLast('/').ifEmpty { "Clip" },
    style = style,
    editable = true,
    sourceUri = sourceUri,
    volumePercent = volumePercent,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
    effect = effect,
    blend = blend,
    opacity = opacity,
    transition = transition,
    transitionDurationMs = transitionDurationMs,
    cropLeft = cropLeft,
    cropRight = cropRight,
    cropTop = cropTop,
    cropBottom = cropBottom,
)

internal fun TimelineStyle.isAudio(): Boolean = when (this) {
    TimelineStyle.AUDIO,
    TimelineStyle.AUDIO_MUSIC,
    TimelineStyle.AUDIO_VOICE,
    TimelineStyle.AUDIO_OTHER -> true
    else -> false
}

/**
 * Whether a lane of this style is a layer lane.
 *
 * `TimelineBlock.isLayer` is the flag the drawing code reads, but a style carries the same
 * information and the two must never disagree — a lane that claims to be a layer lane and holds a
 * clip would get the wrong height.
 */
internal fun TimelineStyle.isLayerStyle(): Boolean = when (this) {
    TimelineStyle.TEXT,
    TimelineStyle.STICKER,
    TimelineStyle.HANDWRITING,
    TimelineStyle.EFFECT,
    TimelineStyle.GROUP,
    -> true

    TimelineStyle.VIDEO,
    TimelineStyle.IMAGE,
    TimelineStyle.AUDIO,
    TimelineStyle.AUDIO_MUSIC,
    TimelineStyle.AUDIO_VOICE,
    TimelineStyle.AUDIO_OTHER,
    -> false
}

/**
 * How tall a lane is.
 *
 * The reference declares two heights and uses them for different kinds of lane:
 * `timeline_clip_item_height` is **56dip** and applies to clips — video, image, audio;
 * `timeline_layer_item_height` is **36dip** and applies to layers — text, sticker, handwriting,
 * effect. This app used 36dip for every lane, which is why its timeline reads as a strip of thin
 * bars next to the reference's.
 *
 * A track can hold both kinds after a clip is dragged onto a layer lane, so the height follows
 * the *tallest* block in the lane rather than the lane's position.
 */
internal fun TimelineTrack.rowHeightDp(): Dp =
    if (blocks.any { !it.isLayer }) TimelineTokens.clipRowHeight else TimelineTokens.layerRowHeight
