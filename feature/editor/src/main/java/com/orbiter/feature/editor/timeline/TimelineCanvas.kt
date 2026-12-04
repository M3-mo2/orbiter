package com.orbiter.feature.editor.timeline

import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.Clip
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.media.ThumbnailStrip
import com.orbiter.core.media.WaveformExtractor
import com.orbiter.core.media.transitionMarkerWidthPx
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.timeline.TimelineTokens
import com.orbiter.feature.editor.EditorEvent
import com.orbiter.feature.editor.EditorMotion
import com.orbiter.feature.editor.EditorUiState
import com.orbiter.feature.editor.TimelineBlock
import com.orbiter.feature.editor.TimelineStyle
import com.orbiter.feature.editor.rowHeightDp
import com.orbiter.feature.editor.displayName
import com.orbiter.feature.editor.isAudio
import com.orbiter.feature.editor.shortLabel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private const val WAVEFORM_BUCKETS = 160
private const val FLING_MIN_VELOCITY_PX_PER_SEC = 120f
private const val FLING_FRICTION = 1.6f

/**
 * The timeline as one drawing surface.
 *
 * The reference wraps a single `TimelineView` in a 2dp rounded frame and overlays a
 * 16dp bookmark strip holding a 70dp marker (`project_editor_timeline.xml`). There is no
 * list, so this composable also has no list: one Canvas, one pointerInput, one draw
 * order (rows, bodies, content, transitions, handles, playhead, ruler).
 */
/**
 * The duration at the boundary between two rendered blocks.
 *
 * `core:media/Transitions.kt` expresses this over `Clip`, because the exporter needs it there and
 * this module renders `TimelineBlock`. The rule is the same: the longer stored value wins, so a
 * transition survives when only one side of the boundary carries it.
 */
private fun transitionDurationBetween(first: TimelineBlock, second: TimelineBlock): Long =
    maxOf(first.transitionDurationMs.coerceAtLeast(0L), second.transitionDurationMs.coerceAtLeast(0L))

@Composable
fun TimelineCanvas(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTransition: (String) -> Unit = {},
) {
    val density = LocalDensity.current
    val ppsPx = with(density) { uiState.pixelsPerSecond.dp.toPx() }
    // Per-lane heights: the reference gives clips 56dip and layers 36dip, and a project can
    // hold both. rowHeights is parallel to uiState.tracks; rowTops is a prefix sum.
    val rowHeightsPx = uiState.tracks.map { with(density) { it.rowHeightDp().toPx() } }
    val rowTopsPx = FloatArray(rowHeightsPx.size)
    run {
        var acc = 0f
        rowHeightsPx.forEachIndexed { i, h ->
            rowTopsPx[i] = acc
            acc += h
        }
    }
    val laneRowHeightPx = with(density) { TimelineTokens.layerRowHeight.toPx() }
    val rulerHeightPx = with(density) { TimelineTokens.timescaleHeight.toPx() }
    val touchSlopPx = with(density) { TimelineTokens.touchSlop.toPx() }
    val handleSlopPx = with(density) { TimelineTokens.trimTouchSlop.toPx() }
    val playheadSlopPx = with(density) { TimelineTokens.playheadTouchSlop.toPx() }
    val minClipWidthPx = with(density) { TimelineTokens.minClipWidth.toPx() }

    val displayDurationMs = uiState.displayDurationMs()
    val contentWidthPx = with(density) {
        (displayDurationMs / 1000f * uiState.pixelsPerSecond).dp.toPx()
    }
    val contentHeightPx = rulerHeightPx + rowHeightsPx.sum()

    val scrollState = remember { mutableFloatStateOf(0f) }
    val verticalScrollState = remember { mutableFloatStateOf(0f) }
    val flingAnim = remember { Animatable(0f) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val trimDelta = remember { mutableFloatStateOf(0f) }
    var trimEdge by remember { mutableStateOf(TimelineTrimEdge.NONE) }
    var moveDelta by remember { mutableStateOf(Offset.Zero) }
    var movingClipId by remember { mutableStateOf<String?>(null) }

    val currentState = rememberUpdatedState(uiState)
    val currentOnEvent = rememberUpdatedState(onEvent)
    val currentOnOpenTransition = rememberUpdatedState(onOpenTransition)
    val currentPpsPx = rememberUpdatedState(ppsPx)

    val handlesAlpha by animateFloatAsState(
        targetValue = if (uiState.selectedClipId == null) 0f else 1f,
        animationSpec = EditorMotion.trimHandles(),
        label = "trim-handles",
    )

    val context = LocalContext.current
    val waveformExtractor = remember(context) { WaveformExtractor(context) }
    val waveforms = remember { mutableStateMapOf<String, List<Float>>() }
    val thumbnailStrip = remember(context) { ThumbnailStrip(context) }
    val thumbnails = remember { mutableStateMapOf<String, List<ImageBitmap>>() }
    val thumbHeightPx = with(density) {
        (TimelineTokens.layerRowHeight - TimelineTokens.clipBorderInset * 2f).toPx()
    }.roundToInt().coerceAtLeast(1)
    val thumbnailFrameWidthPx = with(density) { TimelineTokens.thumbnailFrameWidth.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(TimelineTokens.timelineBg)
            .clip(RoundedCornerShape(TimelineTokens.cornerRadius)),
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val maxVerticalScrollPx = (contentHeightPx - viewportHeightPx).coerceAtLeast(0f)
        val currentViewportWidthPx = rememberUpdatedState(viewportWidthPx)
        val currentViewportHeightPx = rememberUpdatedState(viewportHeightPx)
        val centered = contentWidthPx > viewportWidthPx

        // The ruler stays pinned while the lane rows scroll under it. Keep the offset in
        // range when lanes are removed so a short project cannot be scrolled into blank space.
        LaunchedEffect(maxVerticalScrollPx) {
            verticalScrollState.floatValue = verticalScrollState.floatValue
                .coerceIn(0f, maxVerticalScrollPx)
        }

        // Decode only the audio clips inside the visible window, and never twice: the
        // map is keyed by uri so a zoom or scroll re-uses the same peaks.
        val halfWindowMs = (viewportWidthPx / ppsPx * 500f).toLong()
        val visibleStartMs = if (centered) {
            (uiState.playheadMs - halfWindowMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val visibleEndMs = if (centered) {
            uiState.playheadMs + halfWindowMs
        } else {
            (viewportWidthPx / ppsPx * 1000f).toLong()
        }
        val visibleAudioUris = uiState.tracks
            .flatMap { it.blocks }
            .filter { block ->
                block.style.isAudio() &&
                    block.sourceUri.isNotBlank() &&
                    block.startMs <= visibleEndMs &&
                    block.startMs + block.durationMs >= visibleStartMs
            }
            .map { it.sourceUri }
            .distinct()
        visibleAudioUris.forEach { uri ->
            LaunchedEffect(uri, waveformExtractor) {
                if (!waveforms.containsKey(uri)) {
                    waveforms[uri] = waveformExtractor.extract(uri, WAVEFORM_BUCKETS)
                }
            }
        }

        // A filmstrip is decoded off the main thread, once per (clip, visible size bucket).
        // Until it arrives the clip body is already painted flat, so there is never a hole.
        val visibleThumbBlocks = uiState.tracks
            .flatMap { track -> track.blocks }
            .filter { block ->
                !block.style.isAudio() &&
                    block.sourceUri.isNotBlank() &&
                    block.startMs <= visibleEndMs &&
                    block.startMs + block.durationMs >= visibleStartMs
            }
            .distinctBy { it.id }
        visibleThumbBlocks.forEach { block ->
            val count = thumbnailCount(block, ppsPx, thumbnailFrameWidthPx)
            val key = thumbnailKey(block, count, thumbHeightPx)
            LaunchedEffect(key, block.trimStartMs, block.trimEndMs) {
                if (!thumbnails.containsKey(key)) {
                    val frames = thumbnailStrip.frames(
                        context = context,
                        sourceUri = block.sourceUri,
                        count = count,
                        thumbHeightPx = thumbHeightPx,
                        startMs = block.trimStartMs,
                        endMs = block.trimEndMs,
                    )
                    thumbnails[key] = frames.map { it.asImageBitmap() }
                }
            }
        }

        // The playhead is the anchor: when the content is wider than the viewport the
        // surface scrolls under a fixed, centred playhead. The scroll lives in state and
        // is applied only in the draw phase, never through a scroll container.
        LaunchedEffect(uiState.playheadMs, ppsPx, viewportWidthPx, centered) {
            if (flingJob?.isActive == true) return@LaunchedEffect
            scrollState.floatValue = if (centered) {
                uiState.playheadMs / 1000f * ppsPx - viewportWidthPx / 2f
            } else {
                0f
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        flingJob?.cancel()
                        flingJob = null
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        val state = currentState.value
                        val pps = currentPpsPx.value
                        val viewport = currentViewportWidthPx.value
                        val scroll = scrollState.floatValue
                        val contentWidth = state.contentWidthPx(pps)
                        val isCentered = contentWidth > viewport
                        val playheadX = if (isCentered) {
                            viewport / 2f
                        } else {
                            state.playheadMs / 1000f * pps - scroll
                        }
                        val target = resolveGestureTarget(
                            position = down.position,
                            state = state,
                            ppsPx = pps,
                            scrollPx = scroll,
                            verticalScrollPx = verticalScrollState.floatValue,
                            playheadX = playheadX,
                            rulerHeightPx = rulerHeightPx,
                            rowTopsPx = rowTopsPx,
                            rowHeightsPx = rowHeightsPx,
                                        handleSlopPx = handleSlopPx,
                            playheadSlopPx = playheadSlopPx,
                        )

                        var moved = false
                        var zoomed = false
                        var lastPosition = down.position
                        var previousSpan = 0f
                        var zoomPps = state.pixelsPerSecond

                        var event: PointerEvent
                        do {
                            event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                zoomed = true
                                val first = pressed[0].position
                                val second = pressed[1].position
                                previousSpan = if (previousSpan == 0f) {
                                    (first - second).getDistance()
                                } else {
                                    val span = (first - second).getDistance()
                                    if (span > 0f) {
                                        zoomPps = (zoomPps * (span / previousSpan)).coerceIn(
                                            EditorUiState.MIN_PIXELS_PER_SECOND,
                                            EditorUiState.MAX_PIXELS_PER_SECOND,
                                        )
                                        currentOnEvent.value(EditorEvent.Zoom(zoomPps))
                                    }
                                    span
                                }
                                lastPosition = (first + second) / 2f
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1) {
                                val change = pressed.first()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val delta = change.position - lastPosition
                                lastPosition = change.position
                                if (
                                    !moved &&
                                    (change.position - down.position).getDistance() >= touchSlopPx
                                ) {
                                    moved = true
                                }
                                if (moved && !zoomed) {
                                    when (target) {
                                        is GestureTarget.Playhead -> {
                                            val newMs = (state.playheadMs +
                                                (delta.x / pps * 1000f)).toLong()
                                                .coerceIn(0L, state.displayDurationMs())
                                            currentOnEvent.value(EditorEvent.Seek(newMs, 0L))
                                        }

                                        is GestureTarget.Pan -> {
                                            val maxVertical = (
                                                rulerHeightPx +
                                                    rowHeightsPx.sum() -
                                                    currentViewportHeightPx.value
                                                ).coerceAtLeast(0f)
                                            verticalScrollState.floatValue = (
                                                verticalScrollState.floatValue - delta.y
                                                ).coerceIn(0f, maxVertical)
                                            val newScroll = scrollState.floatValue - delta.x
                                            val anchorX = if (isCentered) viewport / 2f else 0f
                                            val newMs = ((newScroll + anchorX) / pps * 1000f)
                                                .toLong()
                                                .coerceIn(0L, state.displayDurationMs())
                                            scrollState.floatValue = if (isCentered) {
                                                newMs / 1000f * pps - viewport / 2f
                                            } else {
                                                0f
                                            }
                                            currentOnEvent.value(EditorEvent.Seek(newMs, 0L))
                                        }

                                        is GestureTarget.Trim -> {
                                            trimEdge = target.edge
                                            trimDelta.floatValue += delta.x
                                        }

                                        is GestureTarget.Move -> {
                                            if (movingClipId == null) {
                                                movingClipId = target.block.id
                                                currentOnEvent.value(
                                                    EditorEvent.SelectClip(target.block.id),
                                                )
                                            }
                                            moveDelta += delta
                                        }

                                        is GestureTarget.Transition -> Unit

                                        GestureTarget.None -> Unit
                                    }
                                }
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })

                        val stateAfter = currentState.value
                        if (!moved && !zoomed) {
                            when (target) {
                                is GestureTarget.Move ->
                                    currentOnEvent.value(EditorEvent.SelectClip(target.block.id))

                                is GestureTarget.Transition -> {
                                    currentOnEvent.value(EditorEvent.SelectClip(target.block.id))
                                    currentOnOpenTransition.value(target.block.id)
                                }

                                is GestureTarget.Trim ->
                                    currentOnEvent.value(EditorEvent.SelectClip(target.block.id))

                                is GestureTarget.Playhead -> Unit

                                is GestureTarget.Pan -> {
                                    val tappedMs = ((down.position.x +
                                        scrollState.floatValue) / pps * 1000f)
                                        .toLong()
                                        .coerceIn(0L, stateAfter.displayDurationMs())
                                    currentOnEvent.value(EditorEvent.Seek(tappedMs, 0L))
                                    currentOnEvent.value(EditorEvent.SelectClip(null))
                                }

                                GestureTarget.None -> Unit
                            }
                        } else if (!zoomed) {
                            when (target) {
                                is GestureTarget.Trim -> {
                                    val raw = trimDelta.floatValue
                                    val clamped = clampTrimDelta(
                                        block = target.block,
                                        edge = target.edge,
                                        rawPx = raw,
                                        ppsPx = pps,
                                        minWidthPx = minClipWidthPx,
                                    )
                                    val deltaTimeline =
                                        (clamped / pps * 1000f).toLong()
                                    val safeSpeed = target.block.speed.coerceAtLeast(0.01f)
                                    if (deltaTimeline != 0L) {
                                        if (target.edge == TimelineTrimEdge.START) {
                                            val newStart = (target.block.startMs +
                                                deltaTimeline).coerceAtLeast(0L)
                                            val newTrimStart = (target.block.trimStartMs +
                                                (deltaTimeline * safeSpeed).toLong())
                                                .coerceIn(
                                                    0L,
                                                    (target.block.trimEndMs - Clip.MIN_TRIM_MS)
                                                        .coerceAtLeast(0L),
                                                )
                                            currentOnEvent.value(
                                                EditorEvent.TrimClip(
                                                    target.block.id,
                                                    newStart,
                                                    newTrimStart,
                                                    target.block.trimEndMs,
                                                ),
                                            )
                                        } else {
                                            // A layer is not backed by a source clip, so its
                                            // end edge can extend indefinitely; a media clip
                                            // stops at the end of its source media.
                                            val upperBound = if (target.block.isLayer) {
                                                Long.MAX_VALUE
                                            } else {
                                                max(
                                                    target.block.sourceDurationMs,
                                                    target.block.trimEndMs,
                                                )
                                            }
                                            val newTrimEnd = (target.block.trimEndMs +
                                                (deltaTimeline * safeSpeed).toLong())
                                                .coerceIn(
                                                    target.block.trimStartMs + Clip.MIN_TRIM_MS,
                                                    upperBound,
                                                )
                                            currentOnEvent.value(
                                                EditorEvent.TrimClip(
                                                    target.block.id,
                                                    target.block.startMs,
                                                    target.block.trimStartMs,
                                                    newTrimEnd,
                                                ),
                                            )
                                        }
                                    }
                                }

                                is GestureTarget.Move -> {
                                    val rowIndex = stateAfter.tracks
                                        .indexOfFirst { track ->
                                            track.blocks.any { it.id == target.block.id }
                                        }
                                    if (rowIndex >= 0) {
                                        val deltaMs = (moveDelta.x / pps * 1000f).toLong()
                                        val newStart = (target.block.startMs + deltaMs)
                                            .coerceAtLeast(0L)
                                        val rowDelta = (moveDelta.y / laneRowHeightPx).toInt()
                                        val newTrack = (rowIndex + rowDelta)
                                            .coerceIn(0, (stateAfter.tracks.size - 1).coerceAtLeast(0))
                                        if (target.block.isLayer) {
                                            currentOnEvent.value(
                                                EditorEvent.MoveLayer(
                                                    target.block.id,
                                                    newStart,
                                                    newTrack,
                                                ),
                                            )
                                        } else {
                                            currentOnEvent.value(
                                                EditorEvent.MoveClip(
                                                    target.block.id,
                                                    newStart,
                                                    newTrack,
                                                ),
                                            )
                                        }
                                    }
                                }

                                else -> Unit
                            }
                        }

                        // Momentum: a pan that ends while moving keeps scrolling and
                        // decays with the reference's fling feel. The decay runs through
                        // Animatable, never a fixed step per frame.
                        if (!zoomed && moved && target is GestureTarget.Pan) {
                            val velocityX = velocityTracker.calculateVelocity().x
                            if (abs(velocityX) > FLING_MIN_VELOCITY_PX_PER_SEC) {
                                val startScroll = scrollState.floatValue
                                val maxScroll = (stateAfter.contentWidthPx(pps) - viewport)
                                    .coerceAtLeast(0f)
                                flingJob = coroutineScope.launch {
                                    flingAnim.snapTo(startScroll)
                                    flingAnim.animateDecay(
                                        initialVelocity = -velocityX,
                                        animationSpec = exponentialDecay(
                                            frictionMultiplier = FLING_FRICTION,
                                        ),
                                    ) {
                                        val newScroll = value.coerceIn(0f, maxScroll)
                                        scrollState.floatValue = newScroll
                                        val anchorX = if (isCentered) viewport / 2f else 0f
                                        val newMs = ((newScroll + anchorX) / pps * 1000f)
                                            .toLong()
                                            .coerceIn(
                                                0L,
                                                currentState.value.displayDurationMs(),
                                            )
                                        currentOnEvent.value(EditorEvent.Seek(newMs, 0L))
                                    }
                                }
                            }
                        }

                        trimEdge = TimelineTrimEdge.NONE
                        trimDelta.floatValue = 0f
                        moveDelta = Offset.Zero
                        movingClipId = null
                    }
                },
        ) {
            drawTimeline(
                state = uiState,
                scrollPx = scrollState.floatValue,
                verticalScrollPx = verticalScrollState.floatValue,
                ppsPx = ppsPx,
                rulerHeightPx = rulerHeightPx,
                centered = centered,
                trimEdge = trimEdge,
                trimDeltaPx = trimDelta.floatValue,
                moveDelta = moveDelta,
                movingClipId = movingClipId,
                handlesAlpha = handlesAlpha,
                minClipWidthPx = minClipWidthPx,
                rowHeightsPx = rowHeightsPx,
                rowTopsPx = rowTopsPx,
                waveforms = waveforms,
                thumbnails = thumbnails,
                thumbHeightPx = thumbHeightPx,
                thumbnailFrameWidthPx = thumbnailFrameWidthPx,
            )
        }
    }
}

private fun DrawScope.drawTimeline(
    state: EditorUiState,
    scrollPx: Float,
    verticalScrollPx: Float,
    ppsPx: Float,
    rulerHeightPx: Float,
    centered: Boolean,
    trimEdge: TimelineTrimEdge,
    trimDeltaPx: Float,
    moveDelta: Offset,
    movingClipId: String?,
    handlesAlpha: Float,
    minClipWidthPx: Float,
    rowHeightsPx: List<Float>,
    rowTopsPx: FloatArray,
    waveforms: Map<String, List<Float>>,
    thumbnails: Map<String, List<ImageBitmap>>,
    thumbHeightPx: Int,
    thumbnailFrameWidthPx: Float,
) {
    val clipCorner = TimelineTokens.clipCornerRadius.toPx()
    val borderInset = TimelineTokens.clipBorderInset.toPx()
    val itemPadding = TimelineTokens.itemPadding.toPx()
    val handleWidth = TimelineTokens.trimHandleWidth.toPx()

    // 1. Row backgrounds — alternating, no gaps (timeline_track_even_bg/odd_bg).
    // Each lane uses its own height: 56dip for a clip lane, 36dip for a layer lane.
    state.tracks.forEachIndexed { index, _ ->
        val top = rulerHeightPx + rowTopsPx[index] - verticalScrollPx
        drawRect(
            color = if (index % 2 == 0) TimelineTokens.rowEven else TimelineTokens.rowOdd,
            topLeft = Offset(0f, top),
            size = Size(size.width, rowHeightsPx[index]),
        )
    }

    // 2. Clip bodies, their content and badges in one visible pass. The geometry is
    // computed once per block; nothing is remembered or mapped inside the draw lambda.
    state.tracks.forEachIndexed { index, track ->
        val rowTop = rulerHeightPx + rowTopsPx[index] - verticalScrollPx
        val laneHeight = rowHeightsPx[index]
        track.blocks.forEach { block ->
            val geometry = blockGeometry(
                block = block,
                ppsPx = ppsPx,
                scrollPx = scrollPx,
                rowTop = rowTop,
                minWidthPx = minClipWidthPx,
                selected = block.id == state.selectedClipId,
                trimEdge = trimEdge,
                trimDeltaPx = trimDeltaPx,
                moveDelta = if (block.id == movingClipId) moveDelta else Offset.Zero,
            )
            val right = geometry.left + geometry.width
            if (right < 0f || geometry.left > size.width) return@forEach

            drawRoundRect(
                color = block.style.fillColor().let { fill ->
                    if (block.isMuted) fill.copy(alpha = fill.alpha * 0.4f) else fill
                },
                topLeft = Offset(geometry.left, geometry.top),
                size = Size(geometry.width, laneHeight),
                cornerRadius = CornerRadius(clipCorner),
            )

            val count = thumbnailCount(block, ppsPx, thumbnailFrameWidthPx)
            drawClipContent(
                block = block,
                left = geometry.left,
                top = geometry.top,
                width = geometry.width,
                height = laneHeight,
                padding = itemPadding,
                cornerRadius = clipCorner,
                waveform = if (block.sourceUri.isBlank()) {
                    emptyList()
                } else {
                    waveforms[block.sourceUri]
                },
                frames = thumbnails[thumbnailKey(block, count, thumbHeightPx)],
            )

            if (block.id == state.selectedClipId) {
                drawRoundRect(
                    color = OrbiterPalette.Accent,
                    topLeft = Offset(
                        geometry.left + borderInset,
                        geometry.top + borderInset,
                    ),
                    size = Size(
                        (geometry.width - borderInset * 2f).coerceAtLeast(0f),
                        (laneHeight - borderInset * 2f).coerceAtLeast(0f),
                    ),
                    cornerRadius = CornerRadius(clipCorner),
                    style = Stroke(width = TimelineTokens.selectionBorderWidth.toPx()),
                )
            }

            if (
                block.effect != null ||
                block.blend != BlendMode.NORMAL ||
                block.isMuted
            ) {
                drawClipBadges(
                    block = block,
                    left = geometry.left,
                    top = geometry.top,
                    width = geometry.width,
                    height = laneHeight,
                )
            }
        }
    }

    // 3. Transitions sit between adjacent clips, painted after the clip bodies.
    drawTransitions(
        state = state,
        scrollPx = scrollPx,
        verticalScrollPx = verticalScrollPx,
        ppsPx = ppsPx,
        rulerHeightPx = rulerHeightPx,
        rowHeightsPx = rowHeightsPx,
        rowTopsPx = rowTopsPx,
        minClipWidthPx = minClipWidthPx,
        clipCorner = clipCorner,
    )

    // 4. Trim handles on the selected clip — fade, never pop in.
    if (handlesAlpha > 0.01f) {
        val selected = state.tracks.firstNotNullOfOrNull { track ->
            track.blocks.firstOrNull { it.id == state.selectedClipId }
        }
        if (selected != null && selected.editable) {
            val rowIndex = state.tracks.indexOfFirst { track ->
                track.blocks.any { it.id == selected.id }
            }
            if (rowIndex >= 0) {
                val rowTop = rulerHeightPx + rowTopsPx[rowIndex] - verticalScrollPx
                val laneHeight = rowHeightsPx[rowIndex]
                val geometry = blockGeometry(
                    block = selected,
                    ppsPx = ppsPx,
                    scrollPx = scrollPx,
                    rowTop = rowTop,
                    minWidthPx = minClipWidthPx,
                    selected = true,
                    trimEdge = trimEdge,
                    trimDeltaPx = trimDeltaPx,
                    moveDelta = Offset.Zero,
                )
                val alpha = handlesAlpha.coerceIn(0f, 1f)
                drawTrimHandle(
                    x = geometry.left,
                    top = geometry.top,
                    height = laneHeight,
                    width = handleWidth,
                    isStart = true,
                    alpha = alpha,
                )
                drawTrimHandle(
                    x = geometry.left + geometry.width - handleWidth,
                    top = geometry.top,
                    height = laneHeight,
                    width = handleWidth,
                    isStart = false,
                    alpha = alpha,
                )
            }
        }
    }

    if (state.tracks.all { it.blocks.isEmpty() }) {
        val hintPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = OrbiterPalette.AccentMuted.toArgb()
            textSize = 12.sp.toPx()
        }
        drawContext.canvas.nativeCanvas.drawText(
            "Tap Media to add your first clip.",
            TimelineTokens.emptyHintMargin.toPx(),
            rulerHeightPx + (rowHeightsPx.firstOrNull() ?: 0f) * 0.65f,
            hintPaint,
        )
    }

    // Keep the pinned ruler strip clean when the lane rows scroll beneath it.
    if (verticalScrollPx > 0f) {
        drawRect(
            color = TimelineTokens.timelineBg,
            topLeft = Offset.Zero,
            size = Size(size.width, rulerHeightPx),
        )
    }

    // Bookmark strip: 16dp tall, 70dp marker centred (project_editor_timeline.xml).
    val bookmarkWidth = TimelineTokens.bookmarkWidth.toPx()
    val bookmarkHeight = TimelineTokens.bookmarkHeight.toPx()
    drawRoundRect(
        color = TimelineTokens.transitionBorder,
        topLeft = Offset((size.width - bookmarkWidth) / 2f, 0f),
        size = Size(bookmarkWidth, bookmarkHeight),
        cornerRadius = CornerRadius(TimelineTokens.bookmarkCornerRadius.toPx()),
    )

    // 5. Playhead line.
    val playheadX = if (centered) {
        size.width / 2f
    } else {
        state.playheadMs / 1000f * ppsPx - scrollPx
    }
    val headHeight = TimelineTokens.playheadContainer.toPx()
    val headHalfWidth = TimelineTokens.playheadHeadHalfWidth.toPx()
    drawLine(
        color = OrbiterPalette.Accent,
        start = Offset(playheadX, 0f),
        end = Offset(playheadX, size.height),
        strokeWidth = TimelineTokens.playheadLineWidth.toPx(),
    )
    val head = Path().apply {
        moveTo(playheadX - headHalfWidth, 0f)
        lineTo(playheadX + headHalfWidth, 0f)
        lineTo(playheadX, headHeight)
        close()
    }
    drawPath(head, OrbiterPalette.Accent)

    // 6. Ruler on top: per-second ticks, a label every five seconds.
    val tickColor = TimelineTokens.rulerMarks
    val labelColor = TimelineTokens.rulerNumbers
    val labelSize = TimelineTokens.rulerLabelSize.toPx()
    val labelledTickHeight = TimelineTokens.rulerLabelledTickHeight.toPx()
    val shortTickHeight = TimelineTokens.rulerShortTickHeight.toPx()
    val labelPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        color = labelColor.toArgb()
        textSize = labelSize
    }
    val firstSecond = floor(scrollPx / ppsPx).toInt().coerceAtLeast(0)
    val lastSecond = ceil((scrollPx + size.width) / ppsPx).toInt()
    for (second in firstSecond..lastSecond) {
        val x = second * ppsPx - scrollPx
        if (x < 0f || x > size.width) continue
        val labelled = second % 5 == 0
        drawLine(
            color = tickColor,
            start = Offset(
                x,
                if (labelled) rulerHeightPx - labelledTickHeight
                else rulerHeightPx - shortTickHeight,
            ),
            end = Offset(x, rulerHeightPx),
            strokeWidth = if (labelled) 2f else 1f,
        )
        if (labelled) {
            val minutes = second / 60
            val seconds = second % 60
            val label = "$minutes:${seconds.toString().padStart(2, '0')}"
            drawContext.canvas.nativeCanvas.drawText(
                label,
                x + TimelineTokens.rulerLabelPadX.toPx(),
                labelSize + TimelineTokens.rulerLabelPadY.toPx(),
                labelPaint,
            )
        }
    }

}

private fun DrawScope.drawClipBadges(
    block: TimelineBlock,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
) {
    if (width <= 0f || height <= 0f) return
    val labels = buildList {
        if (block.isMuted) add("M")
        block.effect?.let { add(it.type.shortLabel()) }
        if (block.blend != BlendMode.NORMAL) add(block.blend.displayName())
    }
    if (labels.isEmpty()) return

    val textSize = 9.sp.toPx()
    val padX = 3.dp.toPx()
    val padY = 1.dp.toPx()
    val gap = 1.5.dp.toPx()
    val inset = 2.dp.toPx()
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        color = Color.White.toArgb()
        this.textSize = textSize
    }
    var y = top + inset
    labels.forEach { label ->
        val badgeWidth = (paint.measureText(label) + padX * 2f)
            .coerceAtMost((width - inset * 2f).coerceAtLeast(0f))
        val badgeHeight = textSize + padY * 2f
        if (badgeWidth <= 0f || y + badgeHeight > top + height) return
        drawRoundRect(
            color = TimelineTokens.effectLayer.copy(alpha = 0.92f),
            topLeft = Offset(left + inset, y),
            size = Size(badgeWidth, badgeHeight),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawContext.canvas.nativeCanvas.drawText(
            label,
            left + inset + padX,
            y + badgeHeight - padY,
            paint,
        )
        y += badgeHeight + gap
    }
}

private fun DrawScope.drawClipContent(
    block: TimelineBlock,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    padding: Float,
    cornerRadius: Float,
    waveform: List<Float>?,
    frames: List<ImageBitmap>?,
) {
    val contentLeft = left + padding
    val contentTop = top + padding
    val contentWidth = (width - padding * 2f).coerceAtLeast(0f)
    val contentHeight = (height - padding * 2f).coerceAtLeast(0f)
    if (contentWidth <= 0f || contentHeight <= 0f) return

    if (block.style.isAudio()) {
        val mutedAlpha = if (block.isMuted) 0.4f else 1f
        val peakColor = if (block.style == TimelineStyle.AUDIO_VOICE) {
            TimelineTokens.audioVoice
        } else {
            TimelineTokens.audioMusic
        }
        if (waveform == null) {
            // Loading: a flat centre line keeps the row height stable.
            val centreY = contentTop + contentHeight / 2f
            drawLine(
                color = peakColor.copy(alpha = 0.55f * mutedAlpha),
                start = Offset(contentLeft, centreY),
                end = Offset(contentLeft + contentWidth, centreY),
                strokeWidth = 1.dp.toPx(),
            )
        } else if (waveform.isNotEmpty()) {
            val barWidth = contentWidth / waveform.size
            waveform.forEachIndexed { index, value ->
                val level = value.coerceIn(0f, 1f)
                val barHeight = (contentHeight * level).coerceIn(1f, contentHeight)
                drawRect(
                    color = peakColor.copy(alpha = 0.85f * mutedAlpha),
                    topLeft = Offset(
                        contentLeft + index * barWidth,
                        contentTop + (contentHeight - barHeight) / 2f,
                    ),
                    size = Size((barWidth * 0.72f).coerceAtLeast(1f), barHeight),
                )
            }
        }
        if (block.durationMs > 0L) {
            drawFadeTriangle(
                left = contentLeft,
                top = contentTop,
                width = contentWidth,
                height = contentHeight,
                fadeMs = block.fadeInMs,
                durationMs = block.durationMs,
                atStart = true,
            )
            drawFadeTriangle(
                left = contentLeft,
                top = contentTop,
                width = contentWidth,
                height = contentHeight,
                fadeMs = block.fadeOutMs,
                durationMs = block.durationMs,
                atStart = false,
            )
        }
        return
    }

    // A clip is its filmstrip. Until the strip arrives the coloured body underneath
    // remains visible; an empty list is never painted as a hole.
    if (frames.isNullOrEmpty()) return
    val clip = Path().apply {
        addRoundRect(
            RoundRect(
                left = contentLeft,
                top = contentTop,
                right = contentLeft + contentWidth,
                bottom = contentTop + contentHeight,
                cornerRadius = CornerRadius(cornerRadius),
            ),
        )
    }
    clipPath(clip) {
        val slotWidth = contentWidth / frames.size
        frames.forEachIndexed { index, frame ->
            val x = contentLeft + index * slotWidth
            val w = minOf(slotWidth, contentLeft + contentWidth - x).coerceAtLeast(1f)
            drawImage(
                image = frame,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(frame.width, frame.height),
                dstOffset = IntOffset(x.roundToInt(), contentTop.roundToInt()),
                dstSize = IntSize(w.roundToInt(), contentHeight.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}

private fun thumbnailCount(
    block: TimelineBlock,
    ppsPx: Float,
    frameWidthPx: Float,
): Int {
    val widthPx = block.durationMs / 1000f * ppsPx
    return ceil(widthPx / frameWidthPx.coerceAtLeast(1f))
        .toInt()
        .coerceIn(1, 48)
}

private fun thumbnailKey(
    block: TimelineBlock,
    count: Int,
    thumbHeightPx: Int,
): String = "${block.id}|${block.sourceUri}|$count|$thumbHeightPx"

private fun DrawScope.drawTransitions(
    state: EditorUiState,
    scrollPx: Float,
    verticalScrollPx: Float,
    ppsPx: Float,
    rulerHeightPx: Float,
    rowHeightsPx: List<Float>,
    rowTopsPx: FloatArray,
    minClipWidthPx: Float,
    clipCorner: Float,
) {
    val inset = TimelineTokens.clipBorderInset.toPx()
    val buttonPx = TimelineTokens.transitionButtonLarge.toPx()
    val smallPx = TimelineTokens.transitionButtonSmall.toPx()

    state.tracks.forEachIndexed { index, track ->
        val rowTop = rulerHeightPx + rowTopsPx[index] - verticalScrollPx
        val rowHeightPx = rowHeightsPx[index]
        val ordered = track.blocks.sortedBy { it.startMs }
        for (i in 0 until ordered.size - 1) {
            val first = ordered[i]
            val second = ordered[i + 1]
            val transitionDurationMs = transitionDurationBetween(first, second)
            if (transitionDurationMs <= 0L) continue
            val firstGeometry = blockGeometry(
                block = first,
                ppsPx = ppsPx,
                scrollPx = scrollPx,
                rowTop = rowTop,
                minWidthPx = minClipWidthPx,
                selected = false,
                trimEdge = TimelineTrimEdge.NONE,
                trimDeltaPx = 0f,
                moveDelta = Offset.Zero,
            )
            val secondGeometry = blockGeometry(
                block = second,
                ppsPx = ppsPx,
                scrollPx = scrollPx,
                rowTop = rowTop,
                minWidthPx = minClipWidthPx,
                selected = false,
                trimEdge = TimelineTrimEdge.NONE,
                trimDeltaPx = 0f,
                moveDelta = Offset.Zero,
            )
            val range = transitionRange(
                firstLeft = firstGeometry.left,
                firstWidth = firstGeometry.width,
                secondLeft = secondGeometry.left,
                secondWidth = secondGeometry.width,
                durationMs = transitionDurationMs,
                ppsPx = ppsPx,
            )
            val transitionLeft = range[0]
            val transitionRight = range[1]
            if (transitionRight - transitionLeft <= 0f) continue
            drawRoundRect(
                color = TimelineTokens.transitionArea,
                topLeft = Offset(transitionLeft, rowTop + inset),
                size = Size(transitionRight - transitionLeft, rowHeightPx - inset * 2f),
                cornerRadius = CornerRadius(clipCorner),
            )
            drawRoundRect(
                color = TimelineTokens.transitionBorder,
                topLeft = Offset(transitionLeft, rowTop + inset),
                size = Size(transitionRight - transitionLeft, rowHeightPx - inset * 2f),
                cornerRadius = CornerRadius(clipCorner),
                style = Stroke(width = 1.dp.toPx()),
            )
            val centreX = (transitionLeft + transitionRight) / 2f
            val centreY = rowTop + rowHeightPx / 2f
            val radius = minOf(buttonPx, smallPx, rowHeightPx) / 2f
            drawCircle(
                color = TimelineTokens.transitionArea,
                radius = radius,
                center = Offset(centreX, centreY),
            )
            drawCircle(
                color = TimelineTokens.transitionBorder,
                radius = radius,
                center = Offset(centreX, centreY),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

internal fun transitionRange(
    firstLeft: Float,
    firstWidth: Float,
    secondLeft: Float,
    secondWidth: Float,
    durationMs: Long,
    ppsPx: Float,
): FloatArray {
    if (durationMs <= 0L) return floatArrayOf(0f, 0f)
    val overlapLeft = max(firstLeft, secondLeft)
    val overlapRight = minOf(firstLeft + firstWidth, secondLeft + secondWidth)
    val boundary = if (overlapRight > overlapLeft) {
        (overlapLeft + overlapRight) / 2f
    } else {
        firstLeft + firstWidth
    }
    val half = (transitionMarkerWidthPx(durationMs, ppsPx) / 2f).coerceAtLeast(0f)
    return floatArrayOf(boundary - half, boundary + half)
}

private fun DrawScope.drawFadeTriangle(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    fadeMs: Long,
    durationMs: Long,
    atStart: Boolean,
) {
    if (fadeMs <= 0L || durationMs <= 0L || width <= 0f) return
    val fadeWidth = width * (fadeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    if (fadeWidth <= 0f) return
    val bottom = top + height
    val path = Path().apply {
        if (atStart) {
            moveTo(left, bottom)
            lineTo(left + fadeWidth, top)
            lineTo(left, top)
        } else {
            moveTo(left + width, bottom)
            lineTo(left + width - fadeWidth, top)
            lineTo(left + width, top)
        }
        close()
    }
    drawPath(path, Color.Black.copy(alpha = 0.35f))
}

private fun DrawScope.drawTrimHandle(
    x: Float,
    top: Float,
    height: Float,
    width: Float,
    isStart: Boolean,
    alpha: Float,
) {
    val accent = OrbiterPalette.Accent.copy(alpha = alpha)
    val lighter = Color.White.copy(alpha = 0.4f * alpha)
    if (isStart) {
        drawRect(color = lighter, topLeft = Offset(x, top), size = Size(TimelineTokens.trimHandleAccentWidth.toPx(), height))
        drawRect(
            color = accent,
            topLeft = Offset(x + TimelineTokens.trimHandleAccentWidth.toPx(), top),
            size = Size((width - TimelineTokens.trimHandleAccentWidth.toPx()).coerceAtLeast(0f), height),
        )
    } else {
        drawRect(
            color = accent,
            topLeft = Offset(x, top),
            size = Size((width - TimelineTokens.trimHandleAccentWidth.toPx()).coerceAtLeast(0f), height),
        )
        drawRect(
            color = lighter,
            topLeft = Offset(x + width - TimelineTokens.trimHandleAccentWidth.toPx(), top),
            size = Size(TimelineTokens.trimHandleAccentWidth.toPx(), height),
        )
    }
}

private data class BlockGeometry(
    val left: Float,
    val top: Float,
    val width: Float,
)

private fun blockGeometry(
    block: TimelineBlock,
    ppsPx: Float,
    scrollPx: Float,
    rowTop: Float,
    minWidthPx: Float,
    selected: Boolean,
    trimEdge: TimelineTrimEdge,
    trimDeltaPx: Float,
    moveDelta: Offset,
): BlockGeometry {
    val baseLeft = block.startMs / 1000f * ppsPx - scrollPx
    var left = baseLeft
    var width = (block.durationMs / 1000f * ppsPx).coerceAtLeast(minWidthPx)
    if (selected && trimEdge != TimelineTrimEdge.NONE) {
        val clamped = clampTrimDelta(
            block = block,
            edge = trimEdge,
            rawPx = trimDeltaPx,
            ppsPx = ppsPx,
            minWidthPx = minWidthPx,
        )
        if (trimEdge == TimelineTrimEdge.START) {
            left += clamped
            width = (width - clamped).coerceAtLeast(minWidthPx)
        } else {
            width = (width + clamped).coerceAtLeast(minWidthPx)
        }
    }
    return BlockGeometry(
        left = left + moveDelta.x,
        top = rowTop + moveDelta.y,
        width = width,
    )
}

private fun clampTrimDelta(
    block: TimelineBlock,
    edge: TimelineTrimEdge,
    rawPx: Float,
    ppsPx: Float,
    minWidthPx: Float,
): Float {
    val baseStartPx = block.startMs / 1000f * ppsPx
    val baseWidthPx = (block.durationMs / 1000f * ppsPx).coerceAtLeast(minWidthPx)
    val maxShrink = (baseWidthPx - minWidthPx).coerceAtLeast(0f)
    val safeSpeed = block.speed.coerceAtLeast(0.01f)
    return if (edge == TimelineTrimEdge.START) {
        val availableSourcePx = block.trimStartMs / 1000f / safeSpeed * ppsPx
        val maxExtend = minOf(availableSourcePx, baseStartPx).coerceAtLeast(0f)
        rawPx.coerceIn(-maxExtend, maxShrink)
    } else {
        val maxExtend = if (block.isLayer) {
            Float.MAX_VALUE
        } else {
            val availableSourceMs = (block.sourceDurationMs - block.trimEndMs)
                .coerceAtLeast(0L)
            availableSourceMs / 1000f / safeSpeed * ppsPx
        }
        rawPx.coerceIn(-maxShrink, maxExtend)
    }
}

private sealed interface GestureTarget {
    data object Playhead : GestureTarget
    data object Pan : GestureTarget
    data object None : GestureTarget
    data class Trim(val block: TimelineBlock, val edge: TimelineTrimEdge) : GestureTarget
    data class Move(val block: TimelineBlock) : GestureTarget
    data class Transition(val block: TimelineBlock) : GestureTarget
}

private enum class TimelineTrimEdge {
    NONE,
    START,
    END,
}

private fun resolveGestureTarget(
    position: Offset,
    state: EditorUiState,
    ppsPx: Float,
    scrollPx: Float,
    verticalScrollPx: Float,
    playheadX: Float,
    rulerHeightPx: Float,
    rowTopsPx: FloatArray,
    rowHeightsPx: List<Float>,
    handleSlopPx: Float,
    playheadSlopPx: Float,
): GestureTarget {
    // Priority 1: the playhead wins nearest to it.
    if (abs(position.x - playheadX) <= playheadSlopPx) {
        return GestureTarget.Playhead
    }

    // Priority 2: a selected clip's edge trims.
    val selected = state.tracks
        .flatMap { it.blocks }
        .firstOrNull { it.id == state.selectedClipId }
    if (selected != null && selected.editable) {
        val rowIndex = state.tracks.indexOfFirst { track ->
            track.blocks.any { it.id == selected.id }
        }
        if (rowIndex >= 0) {
            val rowTop = rulerHeightPx + rowTopsPx[rowIndex] - verticalScrollPx
            if (position.y >= rowTop && position.y <= rowTop + rowHeightsPx[rowIndex]) {
                val left = selected.startMs / 1000f * ppsPx - scrollPx
                val right = (selected.startMs + selected.durationMs) / 1000f * ppsPx - scrollPx
                if (abs(position.x - left) <= handleSlopPx) {
                    return GestureTarget.Trim(selected, TimelineTrimEdge.START)
                }
                if (abs(position.x - right) <= handleSlopPx) {
                    return GestureTarget.Trim(selected, TimelineTrimEdge.END)
                }
            }
        }
    }

    // Priority 3: a transition marker between two clips opens its sheet.
    state.tracks.forEachIndexed { rowIndex, track ->
        val rowTop = rulerHeightPx + rowTopsPx[rowIndex] - verticalScrollPx
        if (position.y < rowTop || position.y > rowTop + rowHeightsPx[rowIndex]) return@forEachIndexed
        val ordered = track.blocks.sortedBy { it.startMs }
        for (index in 0 until ordered.size - 1) {
            val first = ordered[index]
            val second = ordered[index + 1]
            val transitionDurationMs = transitionDurationBetween(first, second)
            if (transitionDurationMs <= 0L) continue
            val firstLeft = first.startMs / 1000f * ppsPx - scrollPx
            val firstWidth = (first.durationMs / 1000f * ppsPx).coerceAtLeast(1f)
            val secondLeft = second.startMs / 1000f * ppsPx - scrollPx
            val secondWidth = (second.durationMs / 1000f * ppsPx).coerceAtLeast(1f)
            val range = transitionRange(
                firstLeft = firstLeft,
                firstWidth = firstWidth,
                secondLeft = secondLeft,
                secondWidth = secondWidth,
                durationMs = transitionDurationMs,
                ppsPx = ppsPx,
            )
            if (position.x in range[0]..range[1]) {
                return GestureTarget.Transition(first.transition?.let { first } ?: second)
            }
        }
    }

    // Priority 4: a clip body moves (and selects).
    state.tracks.forEachIndexed { rowIndex, track ->
        val rowTop = rulerHeightPx + rowTopsPx[rowIndex] - verticalScrollPx
        if (position.y >= rowTop && position.y <= rowTop + rowHeightsPx[rowIndex]) {
            track.blocks.forEach { block ->
                val left = block.startMs / 1000f * ppsPx - scrollPx
                val right = (block.startMs + block.durationMs) / 1000f * ppsPx - scrollPx
                if (position.x >= left && position.x <= right) {
                    return GestureTarget.Move(block)
                }
            }
        }
    }

    // Priority 5: everywhere else pans.
    return GestureTarget.Pan
}

private fun EditorUiState.displayDurationMs(): Long =
    maxOf(totalDurationMs, EditorUiState.MIN_TIMELINE_DURATION_MS)

private fun EditorUiState.contentWidthPx(ppsPx: Float): Float =
    displayDurationMs() / 1000f * ppsPx

private fun TimelineStyle.fillColor(): Color = when (this) {
    TimelineStyle.VIDEO -> TimelineTokens.videoClip
    TimelineStyle.AUDIO, TimelineStyle.AUDIO_MUSIC -> TimelineTokens.audioMusic
    TimelineStyle.AUDIO_VOICE -> TimelineTokens.audioVoice
    TimelineStyle.AUDIO_OTHER -> TimelineTokens.audioOther
    TimelineStyle.TEXT -> TimelineTokens.textLayer
    TimelineStyle.STICKER -> TimelineTokens.stickerLayer
    TimelineStyle.HANDWRITING -> TimelineTokens.handwritingLayer
    TimelineStyle.IMAGE -> TimelineTokens.videoClip
    TimelineStyle.EFFECT -> TimelineTokens.effectLayer
    TimelineStyle.GROUP -> TimelineTokens.groupLayer
}
