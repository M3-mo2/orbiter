package com.orbiter.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Clip
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.timeline.TimelineTokens

private val ClipShape = RoundedCornerShape(TimelineTokens.clipCornerRadius)
private val TrackHeight = TimelineTokens.layerRowHeight
private val TrackGap = TimelineTokens.rowGap
private val TrackRetargetHeight = TrackHeight + TrackGap

/** Handling closer than this to a timeline edge starts an auto-scroll, capped at 600 dp/s. */
private const val AUTO_SCROLL_MAX_DP_PER_SECOND = 600f

@Composable
fun EditorTimeline(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(TimelineTokens.timelineBg)
            .clipToBounds(),
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val pps = uiState.pixelsPerSecond
        val ppsPx = with(density) { pps.dp.toPx() }
        val displayDurationMs = maxOf(
            uiState.totalDurationMs,
            EditorUiState.MIN_TIMELINE_DURATION_MS,
        )
        val contentWidthPx = with(density) {
            (displayDurationMs / 1000f * pps).dp.toPx() + 64.dp.toPx()
        }
        val maxScroll = (contentWidthPx - viewportWidthPx).coerceAtLeast(0f)
        // User-visible scroll position survives configuration change; it is where they left the timeline.
        var scrollX by rememberSaveable { mutableStateOf(0f) }
        var autoScrollVelocity by remember { mutableStateOf(0f) }

        val autoScrollMarginPx = with(density) { TimelineTokens.autoScrollMargin.toPx() }
        val autoScrollMaxPx = with(density) { AUTO_SCROLL_MAX_DP_PER_SECOND.dp.toPx() }

        fun requestAutoScroll(viewportX: Float) {
            val fromLeft = viewportX
            val fromRight = viewportWidthPx - viewportX
            autoScrollVelocity = when {
                fromLeft < autoScrollMarginPx ->
                    -autoScrollMaxPx *
                        ((autoScrollMarginPx - fromLeft) / autoScrollMarginPx).coerceIn(0f, 1f)
                fromRight < autoScrollMarginPx ->
                    autoScrollMaxPx *
                        ((autoScrollMarginPx - fromRight) / autoScrollMarginPx).coerceIn(0f, 1f)
                else -> 0f
            }
        }

        fun stopAutoScroll() {
            autoScrollVelocity = 0f
        }

        LaunchedEffect(autoScrollVelocity, maxScroll) {
            val velocity = autoScrollVelocity
            if (velocity == 0f) return@LaunchedEffect
            var previousNanos = withFrameNanos { it }
            while (true) {
                val frameNanos = withFrameNanos { it }
                val deltaSeconds = (frameNanos - previousNanos) / 1_000_000_000f
                previousNanos = frameNanos
                scrollX = (scrollX + velocity * deltaSeconds).coerceIn(0f, maxScroll)
            }
        }

        LaunchedEffect(maxScroll) {
            scrollX = scrollX.coerceIn(0f, maxScroll)
        }
        LaunchedEffect(uiState.scrollRequest) {
            uiState.scrollRequest?.let { request ->
                val targetX = request.toMs / 1000f * ppsPx
                scrollX = (targetX - viewportWidthPx / 3f).coerceIn(0f, maxScroll)
            }
        }

        val snapWindowMs = with(density) {
            (EditorUiState.SNAP_DP.dp.toPx() / ppsPx * 1000f).toLong()
        }
        val contentWidthDp = with(density) { contentWidthPx.toDp() }
        val scrollXProvider = { scrollX }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pps, maxScroll) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f) {
                            onEvent(
                                EditorEvent.Zoom(
                                    (pps * zoom).coerceIn(
                                        EditorUiState.MIN_PIXELS_PER_SECOND,
                                        EditorUiState.MAX_PIXELS_PER_SECOND,
                                    ),
                                ),
                            )
                        }
                        if (pan.x != 0f) {
                            scrollX = (scrollX - pan.x).coerceIn(0f, maxScroll)
                        }
                    }
                }
                .pointerInput(pps, maxScroll) {
                    detectTapGestures { offset ->
                        val ms = ((offset.x + scrollX) / ppsPx * 1000f).toLong()
                        onEvent(EditorEvent.Seek(ms, snapWindowMs))
                        onEvent(EditorEvent.SelectClip(null))
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .offset(x = with(density) { (-scrollX).toDp() })
                    .width(contentWidthDp)
                    .fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TimeRuler(
                        pixelsPerSecondPx = ppsPx,
                        onSeek = { ms -> onEvent(EditorEvent.Seek(ms, snapWindowMs)) },
                        onScrubStart = { onEvent(EditorEvent.BeginScrub) },
                        onScrubEnd = { onEvent(EditorEvent.EndScrub) },
                        onAutoScroll = { x -> requestAutoScroll(x) },
                        onAutoScrollStop = { stopAutoScroll() },
                        scrollXProvider = scrollXProvider,
                    )
                    if (uiState.tracks.all { it.blocks.isEmpty() }) {
                        EmptyTimelineHint()
                    } else {
                        val trackHeightPx = with(density) { TrackRetargetHeight.toPx() }
                        uiState.tracks.forEachIndexed { index, track ->
                            TrackRow(
                                track = track,
                                trackIndex = index,
                                trackCount = uiState.tracks.size,
                                trackHeightPx = trackHeightPx,
                                pixelsPerSecondPx = ppsPx,
                                selectedClipId = uiState.selectedClipId,
                                onEvent = onEvent,
                                onAutoScroll = { x -> requestAutoScroll(x) },
                                onAutoScrollStop = { stopAutoScroll() },
                                scrollXProvider = scrollXProvider,
                            )
                        }
                    }
                }
                Playhead(
                    playheadMs = uiState.playheadMs,
                    pixelsPerSecondPx = ppsPx,
                )
            }
        }
    }
}

@Composable
private fun EmptyTimelineHint() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .background(TimelineTokens.rowEven),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = "Tap Media to add your first clip.",
            color = OrbiterPalette.AccentMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
private fun TimeRuler(
    pixelsPerSecondPx: Float,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onAutoScroll: (Float) -> Unit,
    onAutoScrollStop: () -> Unit,
    scrollXProvider: () -> Float,
) {
    val tickColor = TimelineTokens.rulerMarks
    val labelColor = TimelineTokens.rulerNumbers
    val labelTextSize = with(LocalDensity.current) { TimelineTokens.rulerLabelSize.toPx() }
    val labelledTickHeight = with(LocalDensity.current) { 8.dp.toPx() }
    val shortTickHeight = with(LocalDensity.current) { 4.dp.toPx() }
    val labelTop = with(LocalDensity.current) { 2.dp.toPx() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(TimelineTokens.timescaleHeight)
            .pointerInput(pixelsPerSecondPx) {
                detectTapGestures { offset ->
                    onSeek((offset.x / pixelsPerSecondPx * 1000f).toLong())
                }
            }
            .pointerInput(pixelsPerSecondPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onScrubStart()
                        onAutoScroll(offset.x - scrollXProvider())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSeek((change.position.x / pixelsPerSecondPx * 1000f).toLong())
                        onAutoScroll(change.position.x - scrollXProvider())
                    },
                    onDragEnd = {
                        onScrubEnd()
                        onAutoScrollStop()
                    },
                    onDragCancel = {
                        onScrubEnd()
                        onAutoScrollStop()
                    },
                )
            },
    ) {
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = labelColor.toArgb()
            textSize = labelTextSize
        }
        val lastSecond = (size.width / pixelsPerSecondPx).toInt() + 1
        for (second in 0..lastSecond) {
            val x = second * pixelsPerSecondPx
            if (x > size.width) break
            val labelled = second % 5 == 0
            drawLine(
                color = tickColor,
                start = Offset(
                    x,
                    if (labelled) size.height - labelledTickHeight else size.height - shortTickHeight,
                ),
                end = Offset(x, size.height),
                strokeWidth = if (labelled) 2f else 1f,
            )
            if (labelled) {
                val minutes = second / 60
                val seconds = second % 60
                val label = "$minutes:${seconds.toString().padStart(2, '0')}"
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    x + 4f,
                    labelTop + labelTextSize,
                    paint,
                )
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: TimelineTrack,
    trackIndex: Int,
    trackCount: Int,
    trackHeightPx: Float,
    pixelsPerSecondPx: Float,
    selectedClipId: String?,
    onEvent: (EditorEvent) -> Unit,
    onAutoScroll: (Float) -> Unit,
    onAutoScrollStop: () -> Unit,
    scrollXProvider: () -> Float,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .background(
                if (trackIndex % 2 == 0) TimelineTokens.rowEven else TimelineTokens.rowOdd,
            ),
    ) {
        track.blocks.forEach { block ->
            TimelineClipBlock(
                block = block,
                trackIndex = trackIndex,
                trackCount = trackCount,
                trackHeightPx = trackHeightPx,
                pixelsPerSecondPx = pixelsPerSecondPx,
                selected = block.id == selectedClipId,
                onSelect = { onEvent(EditorEvent.SelectClip(block.id)) },
                onTrim = { startMs, trimStartMs, trimEndMs ->
                    onEvent(EditorEvent.TrimClip(block.id, startMs, trimStartMs, trimEndMs))
                },
                onMove = { newStartMs, newTrackIndex ->
                    onEvent(EditorEvent.MoveClip(block.id, newStartMs, newTrackIndex))
                },
                onAutoScroll = onAutoScroll,
                onAutoScrollStop = onAutoScrollStop,
                scrollXProvider = scrollXProvider,
            )
        }
    }
}

@Composable
private fun TimelineClipBlock(
    block: TimelineBlock,
    trackIndex: Int,
    trackCount: Int,
    trackHeightPx: Float,
    pixelsPerSecondPx: Float,
    selected: Boolean,
    onSelect: () -> Unit,
    onTrim: (startMs: Long, trimStartMs: Long, trimEndMs: Long) -> Unit,
    onMove: (newStartMs: Long, newTrackIndex: Int) -> Unit,
    onAutoScroll: (Float) -> Unit,
    onAutoScrollStop: () -> Unit,
    scrollXProvider: () -> Float,
) {
    val density = LocalDensity.current
    val safeSpeed = block.speed.coerceAtLeast(0.01f)
    val minWidthPx = with(density) {
        (Clip.MIN_TRIM_MS / safeSpeed / 1000f * pixelsPerSecondPx)
            .coerceAtLeast(24.dp.toPx())
    }
    val baseStartPx = block.startMs / 1000f * pixelsPerSecondPx
    val baseWidthPx = (block.durationMs / 1000f * pixelsPerSecondPx).coerceAtLeast(minWidthPx)

    // Trim and move offsets are frame-local interaction state: they only exist while a
    // finger is down, so they stay as plain remember state and are not restored.
    var activeEdge by remember(block.id) { mutableStateOf(TrimEdge.NONE) }
    var dragX by remember(block.id) { mutableStateOf(0f) }
    var moveOffset by remember(block.id) { mutableStateOf(Offset.Zero) }
    var isMoving by remember(block.id) { mutableStateOf(false) }

    fun leftClamped(raw: Float): Float {
        val maxShrink = (baseWidthPx - minWidthPx).coerceAtLeast(0f)
        val availableSourcePx = block.trimStartMs / 1000f / safeSpeed * pixelsPerSecondPx
        val maxExtend = minOf(availableSourcePx, baseStartPx).coerceAtLeast(0f)
        return raw.coerceIn(-maxExtend, maxShrink)
    }

    fun rightClamped(raw: Float): Float {
        val maxShrink = (baseWidthPx - minWidthPx).coerceAtLeast(0f)
        val availableSourceMs =
            (block.sourceDurationMs - block.trimEndMs).coerceAtLeast(0L)
        val maxExtend = availableSourceMs / 1000f / safeSpeed * pixelsPerSecondPx
        return raw.coerceIn(-maxShrink, maxExtend)
    }

    val clampedDrag = when (activeEdge) {
        TrimEdge.START -> leftClamped(dragX)
        TrimEdge.END -> rightClamped(dragX)
        TrimEdge.NONE -> 0f
    }
    val trimStartPx = baseStartPx + if (activeEdge == TrimEdge.START) clampedDrag else 0f
    val visualStartPx = trimStartPx + if (isMoving) moveOffset.x else 0f
    val visualWidthPx = when (activeEdge) {
        TrimEdge.START -> (baseWidthPx - clampedDrag).coerceAtLeast(minWidthPx)
        TrimEdge.END -> (baseWidthPx + clampedDrag).coerceAtLeast(minWidthPx)
        TrimEdge.NONE -> baseWidthPx
    }
    val visualOffsetY = if (isMoving) moveOffset.y else 0f

    val fillColor = block.style.fillColor()
    val borderColor = if (selected || isMoving) OrbiterPalette.Accent else Color.Transparent
    val borderWidth = if (selected || isMoving) 2.dp else 0.dp

    Box(
        modifier = Modifier
            .offset(
                x = with(density) { visualStartPx.toDp() },
                y = with(density) { visualOffsetY.toDp() },
            )
            .width(with(density) { visualWidthPx.toDp() })
            .height(TimelineTokens.layerRowHeight)
            .graphicsLayer {
                val lift = if (isMoving) 1.15f else 1f
                scaleX = lift
                scaleY = lift
            }
            .clip(ClipShape)
            .background(fillColor),
    ) {
        // Gesture surface sits behind the content so trim handles keep priority at the
        // clip edges. A tap selects; a drag waits for the standard touch slop.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(block.id) {
                    detectTapGestures { onSelect() }
                }
                .pointerInput(
                    block.id,
                    block.startMs,
                    trackIndex,
                    trackCount,
                    trackHeightPx,
                    pixelsPerSecondPx,
                ) {
                    if (block.editable) {
                        detectDragGestures(
                            onDragStart = {
                                isMoving = true
                                moveOffset = Offset.Zero
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                moveOffset += dragAmount
                                val contentX = baseStartPx + moveOffset.x + change.position.x
                                onAutoScroll(contentX - scrollXProvider())
                            },
                            onDragEnd = {
                                if (isMoving) {
                                    val deltaMs =
                                        (moveOffset.x / pixelsPerSecondPx * 1000f).toLong()
                                    val newStart = (block.startMs + deltaMs)
                                        .coerceAtLeast(0L)
                                    val rowDelta =
                                        (moveOffset.y / trackHeightPx).toInt()
                                    val newTrack =
                                        (trackIndex + rowDelta).coerceIn(0, trackCount - 1)
                                    onMove(newStart, newTrack)
                                }
                                isMoving = false
                                moveOffset = Offset.Zero
                                onAutoScrollStop()
                            },
                            onDragCancel = {
                                isMoving = false
                                moveOffset = Offset.Zero
                                onAutoScrollStop()
                            },
                        )
                    }
                },
        )

        // Clip content is inset from the block edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(TimelineTokens.itemPadding),
        ) {
            Text(
                text = block.title,
                color = OrbiterPalette.OnSurface,
                fontSize = TimelineTokens.layerTextSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp, end = 22.dp),
            )
        }

        // The selection border sits inside the border inset, not on the clip edge.
        if (selected || isMoving) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(TimelineTokens.clipBorderInset)
                    .border(borderWidth, borderColor, ClipShape),
            )
        }

        if (selected && block.editable) {
            TrimHandle(
                modifier = Modifier.align(Alignment.CenterStart),
                gestureKey = "${block.id}-${block.startMs}-${block.trimStartMs}",
                isStart = true,
                onDragStart = {
                    activeEdge = TrimEdge.START
                    dragX = 0f
                },
                onDrag = { amount -> dragX += amount },
                onDragEnd = {
                    val clamped = leftClamped(dragX)
                    val deltaTimeline = (clamped / pixelsPerSecondPx * 1000f).toLong()
                    if (deltaTimeline != 0L) {
                        val newStart = (block.startMs + deltaTimeline).coerceAtLeast(0L)
                        val newTrimStart = (
                            block.trimStartMs +
                                (deltaTimeline * safeSpeed).toLong()
                            ).coerceIn(0L, (block.trimEndMs - Clip.MIN_TRIM_MS).coerceAtLeast(0L))
                        onTrim(newStart, newTrimStart, block.trimEndMs)
                    }
                    activeEdge = TrimEdge.NONE
                    dragX = 0f
                },
            )
            TrimHandle(
                modifier = Modifier.align(Alignment.CenterEnd),
                gestureKey = "${block.id}-${block.trimStartMs}-${block.trimEndMs}",
                isStart = false,
                onDragStart = {
                    activeEdge = TrimEdge.END
                    dragX = 0f
                },
                onDrag = { amount -> dragX += amount },
                onDragEnd = {
                    val clamped = rightClamped(dragX)
                    val deltaTimeline = (clamped / pixelsPerSecondPx * 1000f).toLong()
                    if (deltaTimeline != 0L) {
                        val upperBound = maxOf(
                            block.sourceDurationMs,
                            block.trimEndMs,
                            block.trimStartMs + Clip.MIN_TRIM_MS,
                        )
                        val newTrimEnd = (
                            block.trimEndMs +
                                (deltaTimeline * safeSpeed).toLong()
                            ).coerceIn(block.trimStartMs + Clip.MIN_TRIM_MS, upperBound)
                        onTrim(block.startMs, block.trimStartMs, newTrimEnd)
                    }
                    activeEdge = TrimEdge.NONE
                    dragX = 0f
                },
            )
        }
    }
}

@Composable
private fun TrimHandle(
    modifier: Modifier,
    gestureKey: Any,
    isStart: Boolean,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    Box(
        modifier = modifier
            .width(20.dp)
            .fillMaxHeight()
            .pointerInput(gestureKey) {
                detectHorizontalDragGestures(
                    onDragStart = { onDragStart() },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        onDrag(amount)
                    },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                )
            },
        contentAlignment = if (isStart) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Row(
            modifier = Modifier
                .width(TimelineTokens.trimHandleWidth)
                .fillMaxHeight(),
        ) {
            val lighter = Color.White.copy(alpha = 0.4f)
            if (isStart) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(lighter),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(OrbiterPalette.Accent),
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(OrbiterPalette.Accent),
                )
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(lighter),
                )
            }
        }
    }
}

@Composable
private fun Playhead(
    playheadMs: Long,
    pixelsPerSecondPx: Float,
) {
    val density = LocalDensity.current
    Canvas(modifier = Modifier.fillMaxSize()) {
        val x = playheadMs / 1000f * pixelsPerSecondPx
        if (x < -20f) return@Canvas
        val headHeight = with(density) { TimelineTokens.playheadContainer.toPx() }
        val headHalfWidth = with(density) { 6.dp.toPx() }
        drawLine(
            color = OrbiterPalette.Accent,
            start = Offset(x, headHeight),
            end = Offset(x, size.height),
            strokeWidth = with(density) { 2.dp.toPx() },
        )
        val head = Path().apply {
            moveTo(x - headHalfWidth, 0f)
            lineTo(x + headHalfWidth, 0f)
            lineTo(x, headHeight)
            close()
        }
        drawPath(head, OrbiterPalette.Accent)
    }
}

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

private enum class TrimEdge {
    NONE,
    START,
    END,
}
