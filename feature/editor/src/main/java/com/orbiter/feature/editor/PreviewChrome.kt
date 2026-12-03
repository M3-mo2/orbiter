package com.orbiter.feature.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.timeline.TimelineTokens
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.launch

/** Measurements read from the reference's `project_editor_main_preview.xml`. */
object PreviewChromeTokens {
    val previewBackground = Color(0xFF282A34)
    val spinnerStripBackground = TimelineTokens.spinnerBg
    val watermarkBackground = Color(0x66000000)

    val expandButton = 32.dp
    val expandIcon = 24.dp
    val spinnerStripHeight = 56.dp
    val filterSliderHeight = 66.dp
    val watermarkHeight = 32.dp
    val spinnerTick = 40.dp

    const val shutterFlashMs = 180
    const val previewBoundsMs = 250

    /** The live-drag grid: a fling snaps the duration to a tenth of a second. */
    const val DURATION_SNAP_MS = 100L
}

/** The 32dp expand/collapse control in the preview's top-right corner. */
@Composable
internal fun PreviewExpandButton(
    isFullscreen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen"
    Box(
        modifier = modifier
            .size(PreviewChromeTokens.expandButton)
            .testTag("editor.expand")
            .semantics { contentDescription = label }
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(PreviewChromeTokens.expandIcon)) {
            val stroke = 1.8.dp.toPx()
            val inset = size.width * 0.18f
            val len = size.width * 0.24f
            val corners = listOf(
                Offset(inset, inset) to Offset(inset + len, inset),
                Offset(inset, inset) to Offset(inset, inset + len),
                Offset(size.width - inset, inset) to
                    Offset(size.width - inset - len, inset),
                Offset(size.width - inset, inset) to
                    Offset(size.width - inset, inset + len),
                Offset(inset, size.height - inset) to
                    Offset(inset + len, size.height - inset),
                Offset(inset, size.height - inset) to
                    Offset(inset, size.height - inset - len),
                Offset(size.width - inset, size.height - inset) to
                    Offset(size.width - inset - len, size.height - inset),
                Offset(size.width - inset, size.height - inset) to
                    Offset(size.width - inset, size.height - inset - len),
            )
            if (isFullscreen) {
                // Collapse: each corner points inward.
                corners.forEach { (from, _) ->
                    val toward = Offset(
                        size.width / 2f + (from.x - size.width / 2f) * 0.35f,
                        size.height / 2f + (from.y - size.height / 2f) * 0.35f,
                    )
                    drawLine(
                        color = Color.White,
                        start = from,
                        end = toward,
                        strokeWidth = stroke,
                    )
                }
            } else {
                corners.forEach { (from, to) ->
                    drawLine(
                        color = Color.White,
                        start = from,
                        end = to,
                        strokeWidth = stroke,
                    )
                }
            }
        }
    }
}

/**
 * The reference's signature DurationSpinner: one second is 40dp, the selected value is
 * centred, and a drag changes the selected clip's duration live. It reads out in
 * `mm:ss.S`, and a fling snaps to the nearest tenth of a second.
 */
@Composable
internal fun DurationSpinner(
    block: TimelineBlock,
    onDurationChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val tickPx = with(density) { PreviewChromeTokens.spinnerTick.toPx() }
    val speed = block.speed.coerceAtLeast(Clip.MIN_SPEED)
    val minMs = (Clip.MIN_TRIM_MS / speed).toLong().coerceAtLeast(1L)
    val sourceEnd = maxOf(block.sourceDurationMs, block.trimEndMs)
    val availableSourceMs = (sourceEnd - block.trimStartMs).coerceAtLeast(0L)
    val maxMs = (availableSourceMs / speed).toLong().coerceAtLeast(minMs)

    var currentMs by remember(block.id) {
        mutableFloatStateOf(
            block.durationMs.coerceIn(minMs, maxMs).toFloat(),
        )
    }
    var dragging by remember { mutableStateOf(false) }
    val currentOnChange by rememberUpdatedState(onDurationChange)
    val scope = rememberCoroutineScope()

    LaunchedEffect(block.id, block.durationMs, dragging) {
        if (!dragging) {
            currentMs = block.durationMs.coerceIn(minMs, maxMs).toFloat()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PreviewChromeTokens.spinnerStripHeight)
            .testTag("editor.durationSpinner")
            .background(PreviewChromeTokens.spinnerStripBackground),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(block.id, minMs, maxMs, tickPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        dragging = true
                        var lastX = down.position.x
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var event: PointerEvent
                        do {
                            event = awaitPointerEvent()
                            val change = event.changes.firstOrNull()
                            if (change != null) {
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                if (dx != 0f) {
                                    val next = (currentMs + dx / tickPx * 1000f)
                                        .coerceIn(minMs.toFloat(), maxMs.toFloat())
                                    if (next != currentMs) {
                                        currentMs = next
                                        currentOnChange(next.roundToLong())
                                    }
                                }
                                tracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })

                        val velocityX = tracker.calculateVelocity().x
                        val projected = currentMs + velocityX / tickPx * 1000f * 0.12f
                        val snapped = ((projected / PreviewChromeTokens.DURATION_SNAP_MS)
                            .roundToLong() * PreviewChromeTokens.DURATION_SNAP_MS)
                            .coerceIn(minMs, maxMs)
                        dragging = false
                        scope.launch {
                            val animation = Animatable(currentMs)
                            animation.animateTo(
                                targetValue = snapped.toFloat(),
                                animationSpec = tween(140),
                            ) {
                                currentMs = value
                            }
                            currentMs = snapped.toFloat()
                            currentOnChange(snapped)
                        }
                    }
                },
        ) {
            val centerX = size.width / 2f
            val pxPerMs = tickPx / 1000f
            val firstSecond = floor((currentMs - centerX / pxPerMs) / 1000f)
                .toInt() - 1
            val lastSecond = ceil((currentMs + centerX / pxPerMs) / 1000f)
                .toInt() + 1
            val majorHeight = 22.dp.toPx()
            val minorHeight = 10.dp.toPx()
            for (second in firstSecond..lastSecond) {
                val x = centerX + (second * 1000f - currentMs) * pxPerMs
                if (x < 0f || x > size.width) continue
                val major = second % 5 == 0
                val half = if (major) majorHeight / 2f else minorHeight / 2f
                drawLine(
                    color = if (major) OrbiterPalette.AccentMuted
                    else OrbiterPalette.Muted.copy(alpha = 0.6f),
                    start = Offset(x, size.height / 2f - half),
                    end = Offset(x, size.height / 2f + half),
                    strokeWidth = if (major) 2f else 1f,
                )
            }
            drawLine(
                color = OrbiterPalette.Accent,
                start = Offset(centerX, 0f),
                end = Offset(centerX, size.height),
                strokeWidth = 2.dp.toPx(),
            )
        }
        Text(
            text = formatSpinnerTime(currentMs.roundToLong()),
            color = OrbiterPalette.OnSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp),
        )
    }
}

/** The 66dp intensity slider, shown only for a selected clip that has an effect. */
@Composable
internal fun FilterStrengthSlider(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val effect = block.effect ?: return
    var intensity by remember(block.id, effect.type) {
        mutableFloatStateOf(effect.intensity.coerceIn(0f, 1f))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(PreviewChromeTokens.filterSliderHeight)
            .testTag("editor.filterSlider")
            .background(PreviewChromeTokens.spinnerStripBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Filter strength",
                color = OrbiterPalette.OnSurface,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${(intensity * 100).roundToInt()}",
                color = OrbiterPalette.AccentMuted,
                fontSize = 12.sp,
            )
        }
        Slider(
            value = intensity,
            onValueChange = { intensity = it.coerceIn(0f, 1f) },
            onValueChangeFinished = {
                onEvent(
                    EditorEvent.ApplyClipEffect(
                        block.id,
                        EffectSpec(effect.type, intensity),
                    ),
                )
            },
        )
    }
}

/** The reference's 32dp watermark strip. */
@Composable
internal fun PreviewWatermark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(PreviewChromeTokens.watermarkHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(PreviewChromeTokens.watermarkBackground)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "ORBITER",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** A full-size white sheet that flashes 1 -> 0 over 180ms. */
@Composable
internal fun ShutterOverlay(
    flashSignal: Int,
    modifier: Modifier = Modifier,
) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(flashSignal) {
        if (flashSignal > 0) {
            alpha.snapTo(1f)
            alpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(PreviewChromeTokens.shutterFlashMs),
            )
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(Color.White),
    )
}

internal fun formatSpinnerTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = safe / 60_000L
    val seconds = (safe % 60_000L) / 1_000L
    val tenths = (safe % 1_000L) / 100L
    return String.format(java.util.Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}
