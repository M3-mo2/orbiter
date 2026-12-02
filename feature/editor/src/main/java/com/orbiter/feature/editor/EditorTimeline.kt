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
import androidx.compose.foundation.layout.Spacer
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
import com.orbiter.core.ui.theme.OrbiterPalette

private val ClipShape = RoundedCornerShape(6.dp)
private val TrackHeight = 64.dp
private val TrackGap = 4.dp
private val TrackRetargetHeight = TrackHeight + TrackGap

@Composable
fun EditorTimeline(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(OrbiterPalette.Background)
            .clipToBounds(),
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val pps = uiState.pixelsPerSecond
        val displayDurationMs = maxOf(
            uiState.totalDurationMs,
            EditorUiState.MIN_TIMELINE_DURATION_MS,
        )
        val contentWidthPx = with(density) {
            (displayDurationMs / 1000f * pps).toDp().toPx() + 64.dp.toPx()
        }
        val maxScroll = (contentWidthPx - viewportWidthPx).coerceAtLeast(0f)
        // User-visible scroll position survives configuration change; it is where they left the timeline.
        var scrollX by rememberSaveable { mutableStateOf(0f) }

        LaunchedEffect(maxScroll) {
            scrollX = scrollX.coerceIn(0f, maxScroll)
        }
        LaunchedEffect(uiState.scrollRequest) {
            uiState.scrollRequest?.let { request ->
                val targetX = request.toMs / 1000f * pps
                scrollX = (targetX - viewportWidthPx / 3f).coerceIn(0f, maxScroll)
            }
        }

        val snapWindowMs = with(density) {
            (EditorUiState.SNAP_DP.dp.toPx() / pps * 1000f).toLong()
        }
        val contentWidthDp = with(density) { contentWidthPx.toDp() }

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
                        val ms = ((offset.x + scrollX) / pps * 1000f).toLong()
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
                        pixelsPerSecond = pps,
                        onSeek = { ms -> onEvent(EditorEvent.Seek(ms, snapWindowMs)) },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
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
                                pixelsPerSecond = pps,
                                selectedClipId = uiState.selectedClipId,
                                onEvent = onEvent,
                            )
                            Spacer(modifier = Modifier.height(TrackGap))
                        }
                    }
                }
                Playhead(playheadMs = uiState.playheadMs, pixelsPerSecond = pps)
            }
        }
    }
}

@Composable
private fun EmptyTimelineHint() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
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
    pixelsPerSecond: Float,
    onSeek: (Long) -> Unit,
) {
    val tickColor = OrbiterPalette.Selected
    val labelColor = OrbiterPalette.AccentMuted

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .pointerInput(pixelsPerSecond) {
                detectTapGestures { offset ->
                    onSeek((offset.x / pixelsPerSecond * 1000f).toLong())
                }
            }
            .pointerInput(pixelsPerSecond) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeek((change.position.x / pixelsPerSecond * 1000f).toLong())
                }
            },
    ) {
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = labelColor.toArgb()
            textSize = 10.dp.toPx()
        }
        val lastSecond = (size.width / pixelsPerSecond).toInt() + 1
        for (second in 0..lastSecond) {
            val x = second * pixelsPerSecond
            if (x > size.width) break
            val labelled = second % 5 == 0
            drawLine(
                color = tickColor,
                start = Offset(x, if (labelled) size.height - 18f else size.height - 9f),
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
                    size.height - 20f,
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
    pixelsPerSecond: Float,
    selectedClipId: String?,
    onEvent: (EditorEvent) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .background(OrbiterPalette.Surface.copy(alpha = 0.35f)),
        contentAlignment = Alignment.CenterStart,
    ) {
        track.blocks.forEach { block ->
            TimelineClipBlock(
                block = block,
                trackIndex = trackIndex,
                trackCount = trackCount,
                trackHeightPx = trackHeightPx,
                pixelsPerSecond = pixelsPerSecond,
                selected = block.id == selectedClipId,
                onSelect = { onEvent(EditorEvent.SelectClip(block.id)) },
                onTrim = { startMs, trimStartMs, trimEndMs ->
                    onEvent(EditorEvent.TrimClip(block.id, startMs, trimStartMs, trimEndMs))
                },
                onMove = { newStartMs, newTrackIndex ->
                    onEvent(EditorEvent.MoveClip(block.id, newStartMs, newTrackIndex))
                },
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
    pixelsPerSecond: Float,
    selected: Boolean,
    onSelect: () -> Unit,
    onTrim: (startMs: Long, trimStartMs: Long, trimEndMs: Long) -> Unit,
    onMove: (newStartMs: Long, newTrackIndex: Int) -> Unit,
) {
    val density = LocalDensity.current
    val minWidthPx = with(density) { 24.dp.toPx() }
    val baseStartPx = block.startMs / 1000f * pixelsPerSecond
    val baseWidthPx = (block.durationMs / 1000f * pixelsPerSecond).coerceAtLeast(minWidthPx)
    val safeSpeed = block.speed.coerceAtLeast(0.01f)

    // Trim and move offsets are frame-local interaction state: they only exist while a
    // finger is down, so they stay as plain remember state and are not restored.
    var activeEdge by remember(block.id) { mutableStateOf(TrimEdge.NONE) }
    var dragX by remember(block.id) { mutableStateOf(0f) }
    var moveOffset by remember(block.id) { mutableStateOf(Offset.Zero) }
    var isMoving by remember(block.id) { mutableStateOf(false) }

    fun leftClamped(raw: Float): Float {
        val maxShrink = (baseWidthPx - minWidthPx).coerceAtLeast(0f)
        val availableSourcePx = block.trimStartMs / 1000f / safeSpeed * pixelsPerSecond
        val maxExtend = minOf(availableSourcePx, baseStartPx).coerceAtLeast(0f)
        return raw.coerceIn(-maxExtend, maxShrink)
    }

    fun rightClamped(raw: Float): Float {
        val maxShrink = (baseWidthPx - minWidthPx).coerceAtLeast(0f)
        val availableSourceMs =
            (block.sourceDurationMs - block.trimEndMs).coerceAtLeast(0L)
        val maxExtend = availableSourceMs / 1000f / safeSpeed * pixelsPerSecond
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

    val fillColor = when (block.style) {
        TimelineStyle.VIDEO -> OrbiterPalette.Elevated
        TimelineStyle.AUDIO -> Color(0xFF6843D3)
        TimelineStyle.TEXT -> Color(0xFF2E2C3C)
    }
    val borderColor = if (selected || isMoving) OrbiterPalette.Accent else Color.Transparent
    val borderWidth = when {
        isMoving -> 3.dp
        selected -> 2.dp
        else -> 0.dp
    }

    Box(
        modifier = Modifier
            .offset(
                x = with(density) { visualStartPx.toDp() },
                y = with(density) { visualOffsetY.toDp() },
            )
            .width(with(density) { visualWidthPx.toDp() })
            .height(56.dp)
            .graphicsLayer {
                val lift = if (isMoving) 1.15f else 1f
                scaleX = lift
                scaleY = lift
            }
            .clip(ClipShape)
            .background(fillColor)
            .border(borderWidth, borderColor, ClipShape),
    ) {
        // Gesture surface sits behind the content so trim handles keep priority at the
        // clip edges. A tap selects; a drag waits for the standard 8dp touch slop.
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
                    pixelsPerSecond,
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
                            },
                            onDragEnd = {
                                if (isMoving) {
                                    val deltaMs =
                                        (moveOffset.x / pixelsPerSecond * 1000f).toLong()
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
                            },
                            onDragCancel = {
                                isMoving = false
                                moveOffset = Offset.Zero
                            },
                        )
                    }
                },
        )

        if (block.style == TimelineStyle.VIDEO && !selected) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(OrbiterPalette.Accent),
            )
        }
        Text(
            text = block.title,
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp, end = 14.dp),
        )

        if (selected && block.editable) {
            TrimHandle(
                modifier = Modifier.align(Alignment.CenterStart),
                gestureKey = "${block.id}-${block.startMs}-${block.trimStartMs}",
                onDragStart = {
                    activeEdge = TrimEdge.START
                    dragX = 0f
                },
                onDrag = { amount -> dragX += amount },
                onDragEnd = {
                    val clamped = leftClamped(dragX)
                    val deltaTimeline = (clamped / pixelsPerSecond * 1000f).toLong()
                    if (deltaTimeline != 0L) {
                        val newStart = (block.startMs + deltaTimeline).coerceAtLeast(0L)
                        val newTrimStart = (
                            block.trimStartMs +
                                (deltaTimeline * safeSpeed).toLong()
                            ).coerceIn(0L, (block.trimEndMs - 1L).coerceAtLeast(0L))
                        onTrim(newStart, newTrimStart, block.trimEndMs)
                    }
                    activeEdge = TrimEdge.NONE
                    dragX = 0f
                },
            )
            TrimHandle(
                modifier = Modifier.align(Alignment.CenterEnd),
                gestureKey = "${block.id}-${block.trimStartMs}-${block.trimEndMs}",
                onDragStart = {
                    activeEdge = TrimEdge.END
                    dragX = 0f
                },
                onDrag = { amount -> dragX += amount },
                onDragEnd = {
                    val clamped = rightClamped(dragX)
                    val deltaTimeline = (clamped / pixelsPerSecond * 1000f).toLong()
                    if (deltaTimeline != 0L) {
                        val upperBound = maxOf(block.sourceDurationMs, block.trimEndMs)
                        val newTrimEnd = (
                            block.trimEndMs +
                                (deltaTimeline * safeSpeed).toLong()
                            ).coerceIn(block.trimStartMs + 1L, upperBound)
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
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    Box(
        modifier = modifier
            .width(12.dp)
            .fillMaxHeight()
            .background(OrbiterPalette.Accent)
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
    )
}

@Composable
private fun Playhead(
    playheadMs: Long,
    pixelsPerSecond: Float,
) {
    val density = LocalDensity.current
    Canvas(modifier = Modifier.fillMaxSize()) {
        val x = playheadMs / 1000f * pixelsPerSecond
        if (x < -20f) return@Canvas
        drawLine(
            color = OrbiterPalette.Accent,
            start = Offset(x, 10f),
            end = Offset(x, size.height),
            strokeWidth = with(density) { 2.dp.toPx() },
        )
        val head = Path().apply {
            moveTo(x - 6f, 0f)
            lineTo(x + 6f, 0f)
            lineTo(x, 10f)
            close()
        }
        drawPath(head, OrbiterPalette.Accent)
    }
}

private enum class TrimEdge {
    NONE,
    START,
    END,
}
