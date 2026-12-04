@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.Size
import androidx.media3.effect.AlphaScale
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.Crop
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.VideoCompositorSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.orbiter.core.model.LayerFramePlan
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerFrame
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.TransitionType
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ExportState {
    data class Progress(val fraction: Float) : ExportState

    /**
     * [droppedLayers] names every layer the exporter could not draw. It is empty only
     * when the file contains every video lane and every layer.
     */
    data class Done(
        val uri: String,
        val droppedLayers: List<String> = emptyList(),
    ) : ExportState {
        val skippedLayers: List<String> get() = droppedLayers
        val complete: Boolean get() = droppedLayers.isEmpty()
    }

    data class Failed(val reason: String) : ExportState
}

/** A layer rendered to a PNG that can be used as an image overlay input. */
internal data class RenderedLayer(
    val imageUri: String,
    val width: Int,
    val height: Int,
)

internal fun interface LayerImageRenderer {
    /**
     * Returns null when this layer cannot be drawn, so the caller can report it.
     *
     * [frame] carries the motion values for this instant. A layer with no motion is drawn once
     * with the rest frame; a layer with a motion is drawn once per frame of it, because a still
     * image with a frame rate cannot move.
     */
    fun render(layer: Layer, frame: LayerFrame): RenderedLayer?
}

internal data class ExportCompositionPlan(
    val composition: Composition,
    val aspectRatio: AspectRatio,
    val imageFit: ImageFit,
    val presentation: Presentation,
    val videoEffects: List<Effect>,
    /** The video clips grouped into composited lanes, in lane order. */
    val videoLanes: List<List<Clip>> = emptyList(),
    /** Layer ids that became overlay sequences over the video lanes. */
    val overlayLayerIds: List<String> = emptyList(),
    /** The image sequences composited above the video lanes. */
    val overlaySequences: List<EditedMediaItemSequence> = emptyList(),
    /** The presentation-time windows the compositor ramps, in input order. */
    val transitionWindows: List<TransitionWindow> = emptyList(),
    /** Layers that were not drawn; [ExportState.Done] carries these too. */
    val droppedLayers: List<String> = emptyList(),
) {
    val skippedLayers: List<String> get() = droppedLayers
    val laneCount: Int get() = videoLanes.size
    val sequenceCount: Int get() = composition.sequences.size
}

/**
 * The lane rule lives here as well as in `feature/editor/EditorContract.kt`. Both copies
 * must stay in lockstep: first lane whose last clip ends at or before this clip starts,
 * otherwise a new lane, so touching clips share a lane. The editor is edited by another
 * owner, hence the copy; `ProjectExportLanesTest` pins the same five cases the editor tests.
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

/** Keeps the old no-layer seam for callers that only want the video plan. */
internal fun buildExportComposition(
    clips: List<Clip>,
    aspectRatio: AspectRatio,
    imageFit: ImageFit = ImageFit.FIT,
): ExportCompositionPlan = buildExportComposition(
    clips = clips,
    layers = emptyList(),
    aspectRatio = aspectRatio,
    imageFit = imageFit,
    layerRenderer = null,
)

/**
 * Builds the Transformer composition.
 *
 * A lane with no transition stays one butt-joined sequence, which is simpler and is what
 * most projects need. A lane that crosses a transition is split into one sequence per
 * clip; the incoming sequence starts early by the transition duration, so the two clips
 * exist at the same presentation time and a time-varying [VideoCompositorSettings] can
 * ramp the incoming clip's alpha (or position) while the outgoing clip is still visible.
 */
internal fun buildExportComposition(
    clips: List<Clip>,
    layers: List<Layer>,
    aspectRatio: AspectRatio,
    imageFit: ImageFit = ImageFit.FIT,
    layerRenderer: LayerImageRenderer? = null,
): ExportCompositionPlan {
    val lanes = clips.videoLanes()
    val audioTracks = clips.audioTrackGroups()
    val sequences = mutableListOf<EditedMediaItemSequence>()
    val transitionWindows = mutableListOf<TransitionWindow>()
    var videoInputId = 0

    // Compositor inputs are video sequences in order: video lanes first, then overlays.
    // Audio sequences carry no video and stay at the end so the indices still line up.
    lanes.forEach { lane ->
        if (!lane.hasTransition()) {
            sequences += laneSequence(lane)
            videoInputId += 1
            return@forEach
        }

        var shiftMs = 0L
        val shiftedStarts = LongArray(lane.size)
        val boundaryDurations = LongArray(lane.size)
        val boundaryTypes = arrayOfNulls<TransitionType>(lane.size)
        lane.forEachIndexed { index, clip ->
            if (index > 0) {
                val transition = transitionAt(lane[index - 1], clip)
                if (transition.durationMs > 0L) {
                    boundaryDurations[index] = transition.durationMs
                    boundaryTypes[index] = transition.type
                    shiftMs += transition.durationMs
                }
            }
            shiftedStarts[index] = (clip.startMs - shiftMs).coerceAtLeast(0L)
        }

        val inputIds = IntArray(lane.size)
        lane.forEachIndexed { index, clip ->
            val startUs = shiftedStarts[index] * 1_000L
            val builder = EditedMediaItemSequence.Builder()
            if (startUs > 0L) builder.addGap(startUs)
            builder.addItem(editedItemFor(clip))
            sequences += builder.build()
            inputIds[index] = videoInputId
            videoInputId += 1
        }

        for (index in 1 until lane.size) {
            val durationMs = boundaryDurations[index]
            if (durationMs <= 0L) continue
            val startUs = shiftedStarts[index] * 1_000L
            transitionWindows += TransitionWindow(
                outgoingInputId = inputIds[index - 1],
                incomingInputId = inputIds[index],
                type = boundaryTypes[index] ?: TransitionType.CROSSFADE,
                startUs = startUs,
                endUs = startUs + durationMs * 1_000L,
            )
        }
    }

    val overlaySequences = mutableListOf<EditedMediaItemSequence>()
    val overlayLayerIds = mutableListOf<String>()
    val overlayInputIds = mutableSetOf<Int>()
    val droppedLayers = mutableListOf<String>()
    val orderedLayers = layers
        .filter { it.endMs > it.startMs }
        .sortedWith(compareBy<Layer> { it.zIndex }.thenBy { it.startMs }.thenBy { it.id })
    orderedLayers.forEach { layer ->
        val frames = layerRenderer?.let { renderer ->
            runCatching { layerFrames(layer, renderer) }.getOrNull()
        }
        val sequence = frames?.let { overlaySequence(layer, it) }
        if (sequence == null) {
            droppedLayers += layerLabel(layer)
        } else {
            overlaySequences += sequence
            overlayLayerIds += layer.id
            overlayInputIds += videoInputId
            videoInputId += 1
        }
    }
    sequences += overlaySequences
    audioTracks.forEach { track -> sequences += laneSequence(track) }

    // Layers with no positive duration cannot be drawn, but silently omitting them would
    // make Done lie about the file.
    layers.filter { it.endMs <= it.startMs }.forEach { droppedLayers += layerLabel(it) }

    val presentation = presentationFor(aspectRatio, imageFit)
    val videoEffects = listOf<Effect>(presentation)
    val effects = Effects(emptyList(), videoEffects)
    val builder = if (sequences.isEmpty()) {
        Composition.Builder(EditedMediaItemSequence(emptyList()))
    } else {
        Composition.Builder(sequences)
    }
    builder.setEffects(effects)
    when {
        transitionWindows.isNotEmpty() -> builder.setVideoCompositorSettings(
            TransitionCompositorSettings(transitionWindows, overlayInputIds),
        )
        overlaySequences.isNotEmpty() -> {
            // Overlay PNGs are normalised to the frame so their own canvas position is kept.
            builder.setVideoCompositorSettings(FillFrameCompositorSettings())
        }
    }
    val composition = builder.build()
    return ExportCompositionPlan(
        composition = composition,
        aspectRatio = aspectRatio,
        imageFit = imageFit,
        presentation = presentation,
        videoEffects = videoEffects,
        videoLanes = lanes,
        overlayLayerIds = overlayLayerIds,
        overlaySequences = overlaySequences,
        transitionWindows = transitionWindows,
        droppedLayers = droppedLayers,
    )
}

private fun List<Clip>.hasTransition(): Boolean =
    indices.drop(1).any { index -> transitionAt(this[index - 1], this[index]).durationMs > 0L }

private data class ActiveTransition(
    val durationMs: Long,
    val type: TransitionType,
)

/**
 * A transition needs two clips that touch. The requested length is capped by both clips
 * so the incoming sequence never starts before its own content and the outgoing one never
 * blends past its end.
 */
private fun transitionAt(first: Clip, second: Clip): ActiveTransition {
    val touches = first.startMs + first.timelineDurationMs == second.startMs
    if (!touches) return ActiveTransition(0L, TransitionType.CROSSFADE)
    val requested = transitionDurationBetween(first, second)
    val durationMs = minOf(
        requested,
        first.timelineDurationMs,
        second.timelineDurationMs,
    ).coerceAtLeast(0L)
    if (durationMs <= 0L) return ActiveTransition(0L, TransitionType.CROSSFADE)
    val type = when {
        first.transitionDurationMs > 0L -> first.transition ?: TransitionType.CROSSFADE
        second.transitionDurationMs > 0L -> second.transition ?: TransitionType.CROSSFADE
        else -> TransitionType.CROSSFADE
    }
    return ActiveTransition(durationMs, type)
}

/**
 * Audio keeps the trackIndex grouping the timeline gives it, rather than being folded
 * into the derived video lanes.
 */
private fun List<Clip>.audioTrackGroups(): List<List<Clip>> =
    filter { it.trackIndex > 0 }
        .groupBy { it.trackIndex }
        .toSortedMap()
        .values
        .map { clips -> clips.sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.id }) }

private fun laneSequence(clips: List<Clip>): EditedMediaItemSequence {
    val builder = EditedMediaItemSequence.Builder()
    var cursorUs = 0L
    clips.forEach { clip ->
        val startUs = clip.startMs.coerceAtLeast(0L) * 1_000L
        if (startUs > cursorUs) {
            // Media3 1.5.1 keeps gaps only when the builder is told about them.
            builder.addGap(startUs - cursorUs)
        }
        builder.addItem(editedItemFor(clip))
        val endUs = (clip.startMs.coerceAtLeast(0L) + clip.timelineDurationMs) * 1_000L
        cursorUs = maxOf(cursorUs, endUs)
    }
    return builder.build()
}

private fun editedItemFor(clip: Clip): EditedMediaItem {
    val trimStartMs = clip.trimStartMs.coerceAtLeast(0L)
    val trimEndMs = clip.trimEndMs.coerceAtLeast(0L)
    val mediaItem = MediaItem.Builder()
        .setMediaId(clip.id)
        .setUri(clip.sourceUri)
        .setTag(clip.toClipAudioInfo())
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(trimStartMs)
                .setEndPositionMs(trimEndMs)
                .build(),
        )
        .build()
    val builder = EditedMediaItem.Builder(mediaItem)
    val audioEffects = audioEffectsFor(clip)
    val videoEffects = videoEffectsFor(clip)
    if (audioEffects.isNotEmpty() || videoEffects.isNotEmpty()) {
        builder.setEffects(Effects(audioEffects, videoEffects))
    }
    return builder.build()
}

/**
 * Volume and fades are per-clip audio effects. A clip at its defaults gets no processor,
 * which keeps an untouched export identical to the old one.
 */
internal fun audioEffectsFor(clip: Clip): List<AudioProcessor> {
    val changesGain = clip.isMuted || clip.volumePercent != 100
    val changesFade = clip.fadeInMs > 0L || clip.fadeOutMs > 0L
    val speed = clip.speed.coerceAtLeast(Clip.MIN_SPEED)
    return buildList {
        if (changesGain || changesFade) {
            add(
                GainProcessor(
                    volumePercent = clip.volumePercent,
                    fadeInMs = clip.fadeInMs,
                    fadeOutMs = clip.fadeOutMs,
                    durationMs = clip.timelineDurationMs,
                    isMuted = clip.isMuted,
                ),
            )
        }
        if (speed != 1f) {
            add(SonicAudioProcessor().apply { setSpeed(speed) })
        }
    }
}

/**
 * media3-effect 1.5.1 ships [AlphaScale] (`androidx.media3.effect.AlphaScale(float)`), a
 * GL effect that multiplies the input's alpha. It is applied per item so each clip keeps
 * its own opacity while the project-level presentation stays on the composition.
 */
internal fun videoEffectsFor(clip: Clip): List<Effect> {
    val speed = clip.speed.coerceAtLeast(Clip.MIN_SPEED)
    val opacity = clip.opacity.coerceIn(0f, 1f)
    return buildList {
        // Media3 1.5.1 has no speed field on MediaItem or EditedMediaItem. Speed is a
        // GlEffect set through EditedMediaItem.Builder.setEffects, and the effect reports
        // the shortened presentation duration the Transformer uses for the sequence.
        if (speed != 1f) add(SpeedChangeEffect(speed))
        if (opacity < 1f) add(AlphaScale(opacity))
        cropFor(clip)?.let(::add)
    }
}

/**
 * The crop, as a media3 [Crop].
 *
 * `Crop(float left, float right, float bottom, float top)` takes the four sides of the kept
 * rectangle in normalised coordinates, not four insets: its own constructor asserts
 * `right > left` and `top > bottom`, which is why four zeroes throw. So the model's insets are
 * converted here — `right = 1 - cropRight`, `top = 1 - cropTop` — once, in one place, instead of
 * every caller remembering which of the two spaces it is in.
 *
 * Note also that the platform orders the parameters bottom before top while the model stores top
 * before bottom; a positional call mirrors the crop vertically and still looks plausible.
 *
 * Null when nothing is inset, because an identity crop is a no-op the pipeline would still pay for.
 */
internal fun cropFor(clip: Clip): Crop? {
    if (!clip.isCropped) return null
    val left = clip.cropLeft.coerceIn(0f, MAX_INSET)
    val rightInset = clip.cropRight.coerceIn(0f, MAX_INSET)
    val topInset = clip.cropTop.coerceIn(0f, MAX_INSET)
    val bottom = clip.cropBottom.coerceIn(0f, MAX_INSET)
    // Opposite insets may not consume the frame between them; the assert below would throw.
    if (left + rightInset >= 1f || topInset + bottom >= 1f) return null
    return Crop(
        left,
        1f - rightInset,
        bottom,
        1f - topInset,
    )
}

/** No edge may be inset by more than this share of the frame. */
private const val MAX_INSET = 0.95f

/**
 * The layer's images in timeline order.
 *
 * A motion is a flipbook: one still per [LayerFramePlan.FRAME_RATE] window of the motion, then a
 * single still of the rest state for the remainder. `fromMs` lets the caller skip the frames a
 * previous sequence already covered, so a long layer is not rendered twice.
 */
private fun layerFrames(
    layer: Layer,
    renderer: LayerImageRenderer,
): List<RenderedLayerFrame> {
    val plan = LayerFramePlan.motionFrames(layer, layer.motion, layer.motionDurationMs)
    if (plan.isEmpty()) {
        val rest = renderer.render(layer, LayerFrame.REST) ?: return emptyList()
        return listOf(RenderedLayerFrame(rest, fromMs = 0L, lengthMs = layer.durationMs))
    }
    val frames = mutableListOf<RenderedLayerFrame>()
    plan.forEach { step ->
        val values = layer.motion.frameAt(step.progress)
        val rendered = renderer.render(layer, values) ?: return@forEach
        frames += RenderedLayerFrame(rendered, fromMs = step.startMs, lengthMs = step.durationMs)
    }
    // Whatever the motion did not cover stays at rest, so a 3 s layer with a 400 ms fade shows
    // the layer for the other 2.6 s instead of vanishing when the animation ends.
    val covered = plan.sumOf { it.durationMs }
    if (covered < layer.durationMs) {
        val rest = renderer.render(layer, LayerFrame.REST) ?: return frames
        frames += RenderedLayerFrame(rest, fromMs = covered, lengthMs = layer.durationMs - covered)
    }
    return frames
}

/** One still and the span of the layer it occupies. */
private data class RenderedLayerFrame(
    val rendered: RenderedLayer,
    val fromMs: Long,
    val lengthMs: Long,
)

private fun overlaySequence(layer: Layer, frames: List<RenderedLayerFrame>): EditedMediaItemSequence? {
    if (frames.isEmpty()) return null
    val builder = EditedMediaItemSequence.Builder()
    val startUs = layer.startMs.coerceAtLeast(0L) * 1_000L
    if (startUs > 0L) builder.addGap(startUs)
    frames.forEach { frame ->
        val item = EditedMediaItem.Builder(
            MediaItem.Builder()
                .setMediaId("layer-${layer.id}-${frame.fromMs}")
                .setUri(frame.rendered.imageUri)
                .setMimeType(MIME_PNG)
                .setImageDurationMs(frame.lengthMs)
                .build(),
        )
            .setDurationUs(frame.lengthMs * 1_000L)
            .setFrameRate(LAYER_FRAME_RATE)
            .setRemoveAudio(true)
            .build()
        builder.addItem(item)
    }
    return builder.build()
}

private fun layerLabel(layer: Layer): String = buildString {
    append(layer.kind.name.lowercase())
    append(" layer ")
    append(layer.id)
    if (layer.kind == LayerKind.TEXT && layer.text.isNotBlank()) {
        append(": ")
        append(layer.text)
    }
}

/**
 * The overlay PNGs are full-frame canvases. Scale each compositor input to the output
 * frame so an overlay is not shrunk by its own pixel dimensions.
 */
private class FillFrameCompositorSettings : VideoCompositorSettings {
    private var outputSize: Size? = null
    private var inputSizes: List<Size> = emptyList()

    override fun getOutputSize(inputSizes: List<Size>): Size {
        this.inputSizes = inputSizes
        val size = inputSizes.firstOrNull() ?: Size(1920, 1080)
        outputSize = size
        return size
    }

    override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
        val output = outputSize ?: return OverlaySettings.Builder().build()
        val input = inputSizes.getOrNull(inputId)
            ?: return OverlaySettings.Builder().build()
        if (input.width <= 0 || input.height <= 0) {
            return OverlaySettings.Builder().build()
        }
        return OverlaySettings.Builder()
            .setScale(
                output.width.toFloat() / input.width,
                output.height.toFloat() / input.height,
            )
            .build()
    }
}

/**
 * Draws a layer onto a transparent canvas sized to the project aspect ratio. The PNGs
 * are fed to Media3 as image inputs in overlay sequences; a layer that cannot produce a
 * bitmap is returned as null so the caller reports it instead of dropping it silently.
 */
private class AndroidLayerRenderer(
    private val context: Context,
    private val directory: File,
    aspectRatio: AspectRatio,
) : LayerImageRenderer {
    private val width: Int
    private val height: Int
    private var nextIndex = 0

    init {
        if (aspectRatio.value >= 1f) {
            height = CANVAS_LONG_SIDE
            width = (CANVAS_LONG_SIDE * aspectRatio.value).roundToInt()
        } else {
            width = CANVAS_LONG_SIDE
            height = (CANVAS_LONG_SIDE / aspectRatio.value).roundToInt()
        }
    }

    override fun render(layer: Layer, frame: LayerFrame): RenderedLayer? {
        if (layer.durationMs <= 0L) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        // The motion's own transform: a fade is an alpha on every stroke, a slide is a
        // translation, a zoom is a scale. Applied to the canvas so each draw call inherits it.
        canvas.save()
        canvas.translate(frame.translateX * width, frame.translateY * height)
        if (frame.scale != 1f) {
            canvas.scale(frame.scale, frame.scale, width / 2f, height / 2f)
        }
        val drawn = when (layer.kind) {
            LayerKind.TEXT -> drawText(canvas, layer)
            LayerKind.STICKER -> drawSticker(canvas, layer)
            LayerKind.HANDWRITING, LayerKind.IMAGE -> drawContent(canvas, layer)
        }
        canvas.restore()
        if (!drawn) {
            bitmap.recycle()
            return null
        }
        // `canvas.translate`/`scale` above moved and sized the geometry; the frame's alpha is a
        // property of the layer as a whole, so it is applied once to the finished image. Doing it
        // per stroke would leave a text layer's own antialiasing showing through a fade.
        val composed = if (frame.alpha >= 1f) {
            bitmap
        } else {
            val faded = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(faded).drawBitmap(
                bitmap,
                0f,
                0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = (frame.alpha.coerceIn(0f, 1f) * 255f).roundToInt()
                },
            )
            bitmap.recycle()
            faded
        }
        directory.mkdirs()
        val file = File(directory, "layer-${safeName(layer.id)}-${nextIndex++}.png")
        val written = runCatching {
            file.outputStream().use { output ->
                composed.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
        }.getOrDefault(false)
        composed.recycle()
        if (!written || !file.exists() || file.length() == 0L) return null
        return RenderedLayer(Uri.fromFile(file).toString(), width, height)
    }

    private fun drawText(canvas: Canvas, layer: Layer): Boolean {
        val text = layer.text
        if (text.isBlank()) return false
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb
            textAlign = Paint.Align.CENTER
            textSize = layer.fontSizeSp * height / 360f
            typeface = layerTextTypeface(layer.fontFamily, context)
        }
        val lines = text.split('\n')
        val lineHeight = (paint.descent() - paint.ascent()) * 1.15f
        canvas.save()
        applyTransform(canvas, layer)
        var y = -(lines.size - 1) * lineHeight / 2f - (paint.ascent() + paint.descent()) / 2f
        lines.forEach { line ->
            canvas.drawText(line, 0f, y, paint)
            y += lineHeight
        }
        canvas.restore()
        return true
    }

    private fun drawSticker(canvas: Canvas, layer: Layer): Boolean {
        val loaded = layer.contentUri?.let(::loadBitmap)
        canvas.save()
        applyTransform(canvas, layer)
        if (loaded != null) {
            drawCentred(canvas, loaded)
            loaded.recycle()
        } else {
            drawStickerShape(canvas, layer)
        }
        canvas.restore()
        return true
    }

    private fun drawContent(canvas: Canvas, layer: Layer): Boolean {
        val loaded = layer.contentUri?.let(::loadBitmap) ?: return false
        canvas.save()
        applyTransform(canvas, layer)
        drawCentred(canvas, loaded)
        loaded.recycle()
        canvas.restore()
        return true
    }

    private fun applyTransform(canvas: Canvas, layer: Layer) {
        val centreX = width * (0.5f + layer.transform.x / 2f)
        val centreY = height * (0.5f + layer.transform.y / 2f)
        val scale = layer.transform.scale.coerceAtLeast(0.01f)
        canvas.translate(centreX, centreY)
        canvas.rotate(layer.transform.rotation)
        canvas.scale(scale, scale)
    }

    private fun drawCentred(canvas: Canvas, bitmap: Bitmap) {
        val limit = minOf(width, height) * 0.5f
        val scale = if (bitmap.width > limit || bitmap.height > limit) {
            limit / maxOf(bitmap.width, bitmap.height).toFloat()
        } else {
            1f
        }
        val halfW = bitmap.width * scale / 2f
        val halfH = bitmap.height * scale / 2f
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(-halfW, -halfH, halfW, halfH),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
    }

    private fun drawStickerShape(canvas: Canvas, layer: Layer) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb
            style = Paint.Style.FILL
        }
        val radius = minOf(width, height) * 0.18f
        when (layer.stickerShape?.lowercase()) {
            "square" -> canvas.drawRect(-radius, -radius, radius, radius, paint)
            "triangle" -> {
                val path = Path().apply {
                    moveTo(0f, -radius)
                    lineTo(radius, radius)
                    lineTo(-radius, radius)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "star" -> canvas.drawPath(starPath(radius), paint)
            "heart" -> canvas.drawPath(heartPath(radius), paint)
            else -> canvas.drawCircle(0f, 0f, radius, paint)
        }
    }

    private fun starPath(radius: Float): Path = Path().apply {
        val points = 10
        repeat(points) { index ->
            val r = if (index % 2 == 0) radius else radius * 0.45f
            val angle = -Math.PI / 2 + index * Math.PI / 5
            val x = (cos(angle) * r).toFloat()
            val y = (sin(angle) * r).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun heartPath(radius: Float): Path = Path().apply {
        moveTo(0f, radius * 0.75f)
        cubicTo(
            -radius * 1.4f,
            -radius * 0.1f,
            -radius * 0.65f,
            -radius,
            0f,
            -radius * 0.35f,
        )
        cubicTo(
            radius * 0.65f,
            -radius,
            radius * 1.4f,
            -radius * 0.1f,
            0f,
            radius * 0.75f,
        )
        close()
    }

    private fun loadBitmap(source: String): Bitmap? {
        if (source.isBlank()) return null
        return runCatching {
            val uri = Uri.parse(source)
            when (uri.scheme?.lowercase()) {
                "content", "android.resource" ->
                    context.contentResolver.openInputStream(uri)
                        ?.use { stream -> BitmapFactory.decodeStream(stream) }
                "file" -> uri.path?.let { path -> BitmapFactory.decodeFile(path) }
                null -> BitmapFactory.decodeFile(source)
                else -> context.contentResolver.openInputStream(uri)
                    ?.use { stream -> BitmapFactory.decodeStream(stream) }
            }
        }.getOrNull()
    }

    private fun safeName(value: String): String =
        value.map { if (it.isLetterOrDigit() || it == '-' || it == '_') it else '_' }
            .joinToString("")

    private companion object {
        const val CANVAS_LONG_SIDE = 1080
    }
}

private const val MIME_PNG = "image/png"
private const val LAYER_FRAME_RATE = 30

/**
 * media3-effect 1.5.1 exposes three presentation layouts:
 * [Presentation.LAYOUT_SCALE_TO_FIT], [Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP] and
 * [Presentation.LAYOUT_STRETCH_TO_FIT]. The project's photo display mode chooses between
 * letterboxing and filling the frame; [ImageFit.RANDOM] has no media3 layout of its own, so
 * it falls back to the same letterboxed presentation as [ImageFit.FIT].
 */
internal fun presentationFor(
    aspectRatio: AspectRatio,
    imageFit: ImageFit = ImageFit.FIT,
): Presentation {
    val layout = when (imageFit) {
        ImageFit.FILL -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        ImageFit.FIT, ImageFit.RANDOM -> Presentation.LAYOUT_SCALE_TO_FIT
    }
    return Presentation.createForAspectRatio(aspectRatio.value, layout)
}

/**
 * The face a text layer is drawn in.
 *
 * An unknown family resolves to whatever the platform falls back to — never to an exception —
 * so a layer can never be lost from the file because of a name the device does not have. The
 * picker decides what to *offer* by comparing against the default face; the exporter only has
 * to draw the same thing the editor drew. Exposed for a test because the alternative is
 * asserting on a bitmap.
 */
internal fun layerTextTypeface(family: String?, context: Context? = null): Typeface =
    if (family.isNullOrBlank()) {
        Typeface.DEFAULT
    } else {
        // The reference ships its own faces as assets and the picker offers those first, so a
        // stored family is usually a bundled file name rather than a platform family. Only fall
        // back to the platform when no asset of that name exists.
        bundledTypeface(family, context) ?: Typeface.create(family, Typeface.NORMAL)
    }

/**
 * A typeface from `assets/fonts`, or null when the family is not one of the bundled ones.
 *
 * The files are the reference's own fifteen; see `ReferenceFonts` for the names it offers.
 */
internal fun bundledTypeface(family: String, context: Context?): Typeface? {
    if (context == null) return null
    val assetPath = ReferenceFonts.assetPathFor(family) ?: return null
    return runCatching { Typeface.createFromAsset(context.assets, assetPath) }
        .onFailure { android.util.Log.w("ProjectExporter", "bundled face $assetPath failed", it) }
        .getOrNull()
}

/** The fifteen faces the reference ships in `assets/`, as it names them in its font browser. */
internal object ReferenceFonts {

    /** The stored family name and the asset it maps to. */
    val entries: List<Pair<String, String>> = listOf(
        "Bevan" to "fonts/bevan.ttf",
        "Creepster" to "fonts/creepster-regular.ttf",
        "Goudy StM Italic" to "fonts/goudy_stm_italic.ttf",
        "Great Vibes" to "fonts/greatvibes-regular.ttf",
        "Junction" to "fonts/junction.ttf",
        "Knewave" to "fonts/knewave.ttf",
        "Lato Bold" to "fonts/lato-bold.ttf",
        "League Gothic" to "fonts/leaguegothic.ttf",
        "League Script" to "fonts/leaguescript.ttf",
        "Linden Hill" to "fonts/lindenhill.ttf",
        "Orbitron Bold" to "fonts/orbitron-bold.ttf",
        "Orbitron Medium" to "fonts/orbitron-medium.ttf",
        "Raleway Thin" to "fonts/raleway_thin.ttf",
        "Redressed" to "fonts/redressed.ttf",
        "Sniglet" to "fonts/sniglet.ttf",
    )

    private val byName: Map<String, String> = entries.toMap()

    /** The asset path for a stored family name, or null when the name is a platform family. */
    fun assetPathFor(family: String): String? = byName[family]
}

/**
 * Names the temporary export files. The counter is process-wide and monotonic, so two
 * exports that start in the same millisecond still get different names.
 */
internal object ExportFileNames {
    private val lastTimestamp = AtomicLong(Long.MIN_VALUE)

    fun next(directory: File, nowMs: Long): File {
        directory.mkdirs()
        while (true) {
            val previous = lastTimestamp.get()
            val candidate = if (previous == Long.MIN_VALUE) {
                nowMs
            } else {
                maxOf(nowMs, previous + 1L)
            }
            if (lastTimestamp.compareAndSet(previous, candidate)) {
                return File(directory, "export-$candidate.mp4")
            }
        }
    }
}

internal interface ExportCallbacks {
    fun onCompleted()

    fun onError(reason: String)
}

internal interface ExportEngine {
    fun start(composition: Composition, outputPath: String)

    fun cancel()

    fun currentProgress(): Float

    fun release()
}

internal fun interface ExportEngineFactory {
    fun create(context: Context, callbacks: ExportCallbacks): ExportEngine
}

internal object TransformerExportEngineFactory : ExportEngineFactory {
    override fun create(context: Context, callbacks: ExportCallbacks): ExportEngine =
        TransformerExportEngine(context, callbacks)
}

private class TransformerExportEngine(
    context: Context,
    private val callbacks: ExportCallbacks,
) : ExportEngine {
    private val progressHolder = ProgressHolder()
    private val transformer = Transformer.Builder(context)
        .setListener(
            object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult,
                ) {
                    callbacks.onCompleted()
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    callbacks.onError(exportException.message ?: "Export failed")
                }
            },
        )
        .build()

    override fun start(composition: Composition, outputPath: String) {
        transformer.start(composition, outputPath)
    }

    override fun cancel() {
        transformer.cancel()
    }

    override fun currentProgress(): Float {
        val state = transformer.getProgress(progressHolder)
        return if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
            (progressHolder.progress / 100f).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    override fun release() {
        transformer.cancel()
    }
}

/**
 * Exports the timeline through Media3's Transformer and copies the result into the
 * gallery. The transform itself needs a device; the JVM tests cover the failure, names,
 * aspect effect and cancellation seams.
 */
class ProjectExporter internal constructor(
    private val context: Context,
    private val engineFactory: ExportEngineFactory,
    private val clock: () -> Long,
) {
    constructor(context: Context) : this(
        context = context,
        engineFactory = TransformerExportEngineFactory,
        clock = System::currentTimeMillis,
    )

    private val lock = Any()
    private var activeExport: ActiveExport? = null

    suspend fun export(
        clips: List<Clip>,
        layers: List<Layer>,
        aspectRatio: AspectRatio,
        imageFit: ImageFit = ImageFit.FIT,
        onState: (ExportState) -> Unit,
    ): Result<String> {
        if (clips.isEmpty()) {
            val reason = "The timeline has no clips to export."
            onState(ExportState.Failed(reason))
            return Result.failure(IllegalStateException(reason))
        }

        val tempFile = ExportFileNames.next(context.cacheDir, clock())
        val overlayDirectory = File(
            context.cacheDir,
            "export-layers-${tempFile.nameWithoutExtension}",
        )
        val run = ActiveExport(tempFile)
        synchronized(lock) {
            if (activeExport != null) {
                val reason = "An export is already running."
                onState(ExportState.Failed(reason))
                return Result.failure(IllegalStateException(reason))
            }
            activeExport = run
        }

        val handler = Handler(Looper.getMainLooper())
        var progressRunnable: Runnable? = null
        var engine: ExportEngine? = null
        try {
            val plan = buildExportComposition(
                clips = clips,
                layers = layers,
                aspectRatio = aspectRatio,
                imageFit = imageFit,
                layerRenderer = AndroidLayerRenderer(context, overlayDirectory, aspectRatio),
            )
            engine = engineFactory.create(
                context,
                object : ExportCallbacks {
                    override fun onCompleted() {
                        run.finish(ExportOutcome.Completed)
                    }

                    override fun onError(reason: String) {
                        run.finish(ExportOutcome.Error(reason))
                    }
                },
            )
            run.engine = engine
            if (!run.finished.get()) {
                val progress = object : Runnable {
                    override fun run() {
                        val runningEngine = run.engine
                        if (run.finished.get() || runningEngine == null) return
                        onState(ExportState.Progress(runningEngine.currentProgress()))
                        if (!run.finished.get()) handler.postDelayed(this, PROGRESS_INTERVAL_MS)
                    }
                }
                progressRunnable = progress
                handler.postDelayed(progress, PROGRESS_INTERVAL_MS)
                engine.start(plan.composition, tempFile.absolutePath)
            }

            val outcome = run.completion.await()
            return when (outcome) {
                ExportOutcome.Completed -> {
                    val uri = try {
                        withContext(Dispatchers.IO) { copyToGallery(tempFile) }
                    } catch (error: Throwable) {
                        val reason = error.message ?: STORAGE_ERROR
                        onState(ExportState.Failed(reason))
                        return Result.failure(IOException(reason, error))
                    }
                    onState(ExportState.Done(uri, plan.droppedLayers))
                    Result.success(uri)
                }

                is ExportOutcome.Error -> {
                    onState(ExportState.Failed(outcome.reason))
                    Result.failure(IllegalStateException(outcome.reason))
                }

                ExportOutcome.Cancelled -> {
                    onState(ExportState.Failed(CANCELLED))
                    Result.failure(IllegalStateException(CANCELLED))
                }
            }
        } catch (cancelled: CancellationException) {
            run.finish(ExportOutcome.Cancelled)
            throw cancelled
        } catch (error: Throwable) {
            val reason = error.message ?: "Cannot export project."
            run.finish(ExportOutcome.Error(reason))
            onState(ExportState.Failed(reason))
            return Result.failure(error)
        } finally {
            progressRunnable?.let(handler::removeCallbacks)
            engine?.release()
            tempFile.delete()
            overlayDirectory.deleteRecursively()
            synchronized(lock) {
                if (activeExport === run) activeExport = null
            }
        }
    }

    fun cancel() {
        val run = synchronized(lock) { activeExport } ?: return
        if (run.finished.get()) return
        run.engine?.cancel()
        run.finish(ExportOutcome.Cancelled)
        run.file.delete()
    }

    private fun copyToGallery(tempFile: File): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            copyToGalleryQ(tempFile)
        } else {
            copyToGalleryLegacy(tempFile)
        }
    }

    private fun copyToGalleryQ(tempFile: File): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, tempFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Video.Media.RELATIVE_PATH, GALLERY_FOLDER)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY,
        )
        val uri = resolver.insert(collection, values)
            ?: throw IOException(STORAGE_ERROR)
        return try {
            resolver.openOutputStream(uri)?.use { output ->
                tempFile.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException(STORAGE_ERROR)
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    @Suppress("DEPRECATION")
    private fun copyToGalleryLegacy(tempFile: File): String {
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val folder = File(movies, "ORBITER")
        if (!folder.exists() && !folder.mkdirs()) {
            throw IOException(STORAGE_ERROR)
        }
        val target = File(folder, tempFile.name)
        tempFile.copyTo(target, overwrite = true)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            arrayOf(MIME_TYPE),
            null,
        )
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.TITLE, target.nameWithoutExtension)
            put(MediaStore.Video.Media.DISPLAY_NAME, target.name)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Video.Media.DATA, target.absolutePath)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: throw IOException(STORAGE_ERROR)
        return uri.toString()
    }

    private class ActiveExport(
        val file: File,
    ) {
        val completion = CompletableDeferred<ExportOutcome>()
        val finished = AtomicBoolean(false)

        @Volatile
        var engine: ExportEngine? = null

        fun finish(outcome: ExportOutcome) {
            if (finished.compareAndSet(false, true)) {
                completion.complete(outcome)
            }
        }
    }

    private sealed interface ExportOutcome {
        data object Completed : ExportOutcome
        data class Error(val reason: String) : ExportOutcome
        data object Cancelled : ExportOutcome
    }

    private companion object {
        const val PROGRESS_INTERVAL_MS = 200L
        const val MIME_TYPE = "video/mp4"
        const val GALLERY_FOLDER = "Movies/ORBITER"
        const val STORAGE_ERROR =
            "Cannot save because there is not enough storage"
        const val CANCELLED = "Cancelled"
    }
}
