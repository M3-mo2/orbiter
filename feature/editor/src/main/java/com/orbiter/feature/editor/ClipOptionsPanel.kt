package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.ui.theme.OrbiterPalette
import java.util.Locale
import kotlin.math.roundToInt

private val optionLabelColor = Color(0xFFD2D2D3)
private val optionDividerColor = Color(0xFF2E3036)

private const val FADE_LIMIT_MS = 2_000L
private const val FADE_STEP_MS = 100L

private data class RatioChip(val label: String, val aspect: AspectRatio?)

private val cropRatioChips = listOf(
    RatioChip("Free", null),
    RatioChip("16:9", AspectRatio.RATIO_16_9),
    RatioChip("9:16", AspectRatio.RATIO_9_16),
    RatioChip("1:1", AspectRatio.RATIO_1_1),
    RatioChip("4:3", AspectRatio.RATIO_4_3),
    RatioChip("3:4", AspectRatio.RATIO_3_4),
)

private data class TintSwatch(val label: String, val colorArgb: Long, val key: String)

private val tintSwatches = listOf(
    TintSwatch("None", 0x00000000L, "None"),
    TintSwatch("Warm", 0xFFFFB37AL, "Warm"),
    TintSwatch("Cool", 0xFF7AB8FFL, "Cool"),
    TintSwatch("Sepia", 0xFFC9A66BL, "Sepia"),
    TintSwatch("Mono", 0xFF9A9A9AL, "Mono"),
    TintSwatch("Vivid", 0xFF37E0C8L, "Vivid"),
)

/**
 * The reference's options for exactly one selected clip: eleven labelled rows in its order.
 * Opacity, Fade and Layer act on the clip; Animation is the only row that still states a
 * reason instead of pretending to work.
 */
@Composable
internal fun ClipOptionsPanel(
    block: TimelineBlock,
    aspectRatio: AspectRatio,
    playheadMs: Long,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("editor.clipOptionsPanel"),
    ) {
        ClipOption.entries.forEach { option ->
            ClipOptionRow(
                option = option,
                block = block,
                aspectRatio = aspectRatio,
                playheadMs = playheadMs,
                onEvent = onEvent,
            )
            OptionDivider()
        }
    }
}

/** What the panel shows before a clip is chosen: project-wide settings. */
@Composable
internal fun ProjectOptionsPanel(
    aspectRatio: AspectRatio,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("editor.projectOptions"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "These options apply to the whole project.",
            color = optionLabelColor,
            fontSize = 11.sp,
            modifier = Modifier.testTag("editor.projectOptions.note"),
        )
        Text(
            text = "Aspect ratio",
            color = optionLabelColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AspectRatio.entries.forEach { ratio ->
                PanelChip(
                    label = ratio.label,
                    selected = aspectRatio == ratio,
                    onClick = { onEvent(EditorEvent.SetAspectRatio(ratio)) },
                    testTag = "editor.projectRatio.${ratio.name}",
                )
            }
        }
    }
}

@Composable
private fun ClipOptionRow(
    option: ClipOption,
    block: TimelineBlock,
    aspectRatio: AspectRatio,
    playheadMs: Long,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("editor.clipOption")
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = option.label,
            color = optionLabelColor,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(96.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            val reason = option.disabledReason
            if (reason != null) {
                DisabledReason(reason)
            } else {
                when (option) {
                    ClipOption.TRIM_SPLIT -> TrimSplitControl(block, playheadMs, onEvent)
                    ClipOption.SPEED -> SpeedControl(block, onEvent)
                    ClipOption.VOLUME -> VolumeControl(block, onEvent)
                    ClipOption.CROP -> CropControl(aspectRatio, onEvent)
                    ClipOption.ROTATE -> RotateControl(block, onEvent)
                    ClipOption.COLOR -> ColorControl(block, onEvent)
                    ClipOption.FILTER -> FilterControl(block, onEvent)
                    ClipOption.OPACITY -> OpacityControl(block, onEvent)
                    ClipOption.FADE -> FadeControl(block, onEvent)
                    ClipOption.LAYER -> LayerControl(block, onEvent)
                    ClipOption.ANIMATION -> MotionControl(block, onEvent)
                }
            }
        }
    }
}

@Composable
private fun DisabledReason(reason: String) {
    Text(
        text = reason,
        color = OrbiterPalette.Muted,
        fontSize = 10.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor.clipOption.reason")
            .semantics { contentDescription = reason },
    )
}

@Composable
private fun TrimSplitControl(
    block: TimelineBlock,
    playheadMs: Long,
    onEvent: (EditorEvent) -> Unit,
) {
    var start by remember(block.id, block.trimStartMs) {
        mutableLongStateOf(block.trimStartMs)
    }
    var end by remember(block.id, block.trimEndMs) {
        mutableLongStateOf(block.trimEndMs)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NumericStepper(
            label = "Start",
            value = start,
            testTag = "editor.trim.start",
            onStep = { delta ->
                start = (start + delta).coerceIn(0L, (end - 200L).coerceAtLeast(0L))
                onEvent(
                    EditorEvent.TrimClip(
                        clipId = block.id,
                        startMs = block.startMs,
                        trimStartMs = start,
                        trimEndMs = end,
                    ),
                )
            },
        )
        NumericStepper(
            label = "End",
            value = end,
            testTag = "editor.trim.end",
            onStep = { delta ->
                val sourceEnd = maxOf(block.sourceDurationMs, block.trimEndMs).coerceAtLeast(200L)
                end = (end + delta).coerceIn((start + 200L).coerceAtMost(sourceEnd), sourceEnd)
                onEvent(
                    EditorEvent.TrimClip(
                        clipId = block.id,
                        startMs = block.startMs,
                        trimStartMs = start,
                        trimEndMs = end,
                    ),
                )
            },
        )
        PanelChip(
            label = "Split",
            selected = false,
            onClick = { onEvent(EditorEvent.SplitAtPlayhead) },
            testTag = "editor.trim.split",
        )
        Text(
            text = "at ${formatSeconds(playheadMs)}",
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun NumericStepper(
    label: String,
    value: Long,
    testTag: String,
    onStep: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
            modifier = Modifier.width(28.dp),
        )
        StepperButton(text = "-", onClick = { onStep(-500L) }, testTag = "$testTag.minus")
        Text(
            text = formatSeconds(value),
            color = optionLabelColor,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(38.dp),
        )
        StepperButton(text = "+", onClick = { onStep(500L) }, testTag = "$testTag.plus")
    }
}

@Composable
private fun StepperButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(OrbiterPalette.Surface)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = optionLabelColor, fontSize = 12.sp)
    }
}

@Composable
private fun SpeedControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var speed by remember(block.id, block.speed) {
        mutableFloatStateOf(block.speed.coerceIn(0.25f, 4f))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = speed,
            onValueChange = { speed = it },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipSpeed(block.id, snapSpeed(speed)))
            },
            valueRange = 0.25f..4f,
            steps = 14,
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag("editor.speed.slider"),
        )
        Text(
            text = "1×",
            color = OrbiterPalette.AccentMuted,
            fontSize = 9.sp,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = formatSpeed(speed),
            color = optionLabelColor,
            fontSize = 10.sp,
            modifier = Modifier
                .width(34.dp)
                .testTag("editor.speed.value"),
        )
    }
}

@Composable
private fun VolumeControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var volume by remember(block.id, block.volumePercent) {
        mutableFloatStateOf(block.volumePercent.toFloat())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = volume.coerceIn(0f, 200f),
            onValueChange = { volume = it },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipVolume(block.id, volume.roundToInt()))
            },
            valueRange = 0f..200f,
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag("editor.volume.slider"),
        )
        Text(
            text = "${volume.roundToInt()}%",
            color = optionLabelColor,
            fontSize = 10.sp,
            modifier = Modifier.width(38.dp),
        )
        Text(
            text = "Mute",
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
        )
        Switch(
            checked = block.isMuted,
            onCheckedChange = { onEvent(EditorEvent.SetClipMuted(block.id, it)) },
            modifier = Modifier.testTag("editor.volume.mute"),
        )
    }
}

@Composable
private fun CropControl(
    aspectRatio: AspectRatio,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cropRatioChips.forEach { chip ->
            PanelChip(
                label = chip.label,
                selected = chip.aspect != null && aspectRatio == chip.aspect,
                onClick = { onEvent(EditorEvent.SetAspectRatio(chip.aspect)) },
                testTag = "editor.crop.${chip.label}",
            )
        }
        // The chips above set the *project* ratio. Cropping the clip itself is a different
        // operation and needs its own entry, or the row offers ratios while the word says crop.
        PanelChip(
            label = "Crop clip",
            selected = false,
            onClick = { onEvent(OpenCrop) },
            testTag = "editor.crop.clip",
        )
    }
}

@Composable
private fun RotateControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelChip(
            label = "Left 90",
            selected = false,
            onClick = { onEvent(EditorEvent.RotateClip(block.id, -1)) },
            testTag = "editor.rotate.left",
        )
        PanelChip(
            label = "Right 90",
            selected = false,
            onClick = { onEvent(EditorEvent.RotateClip(block.id, 1)) },
            testTag = "editor.rotate.right",
        )
        PanelChip(
            label = "Mirror H",
            selected = block.flipHorizontal,
            onClick = { onEvent(EditorEvent.FlipClip(block.id, true)) },
            testTag = "editor.rotate.horizontal",
        )
        PanelChip(
            label = "Mirror V",
            selected = block.flipVertical,
            onClick = { onEvent(EditorEvent.FlipClip(block.id, false)) },
            testTag = "editor.rotate.vertical",
        )
        Text(
            text = "${block.rotationQuarterTurns * 90} deg",
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun ColorControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var brightness by remember(block.id, block.brightness) {
        mutableIntStateOf(block.brightness)
    }
    var contrast by remember(block.id, block.contrast) {
        mutableIntStateOf(block.contrast)
    }
    var saturation by remember(block.id, block.saturation) {
        mutableIntStateOf(block.saturation)
    }
    fun emit() = onEvent(
        EditorEvent.SetClipColor(block.id, brightness, contrast, saturation),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorSlider(
            label = "B",
            value = brightness,
            testTag = "editor.color.brightness",
            onChange = { brightness = it },
            onFinished = { emit() },
            modifier = Modifier.weight(1f),
        )
        ColorSlider(
            label = "C",
            value = contrast,
            testTag = "editor.color.contrast",
            onChange = { contrast = it },
            onFinished = { emit() },
            modifier = Modifier.weight(1f),
        )
        ColorSlider(
            label = "S",
            value = saturation,
            testTag = "editor.color.saturation",
            onChange = { saturation = it },
            onFinished = { emit() },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ColorSlider(
    label: String,
    value: Int,
    testTag: String,
    onChange: (Int) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "$label $value",
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
            maxLines = 1,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            onValueChangeFinished = onFinished,
            valueRange = -100f..100f,
            modifier = Modifier
                .height(22.dp)
                .testTag(testTag),
        )
    }
}

@Composable
private fun FilterControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tintSwatches.forEach { swatch ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable {
                        onEvent(
                            EditorEvent.SetClipTint(
                                block.id,
                                swatch.key.takeUnless { it == "None" },
                            ),
                        )
                    }
                    .padding(2.dp)
                    .testTag("editor.filter.${swatch.key}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(swatch.colorArgb))
                        .border(
                            width = if (block.colorTint == swatch.key.takeUnless { it == "None" }) {
                                2.dp
                            } else {
                                1.dp
                            },
                            color = if (swatch.key == "None") {
                                optionLabelColor
                            } else {
                                optionDividerColor
                            },
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = swatch.label,
                    color = OrbiterPalette.Muted,
                    fontSize = 8.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OpacityControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var opacity by remember(block.id, block.opacity) {
        mutableFloatStateOf(block.opacity.coerceIn(0f, 1f))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = opacity,
            onValueChange = { opacity = it.coerceIn(0f, 1f) },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipOpacity(block.id, opacity))
            },
            valueRange = 0f..1f,
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag("editor.opacity.slider"),
        )
        Text(
            text = "${(opacity * 100f).roundToInt()}%",
            color = optionLabelColor,
            fontSize = 10.sp,
            modifier = Modifier.width(38.dp),
        )
    }
}

@Composable
private fun FadeControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FadeStepper(
            label = "Fade in",
            value = block.fadeInMs,
            testTag = "editor.fade.in",
            onChange = { onEvent(EditorEvent.SetClipFadeIn(block.id, it)) },
        )
        FadeStepper(
            label = "Fade out",
            value = block.fadeOutMs,
            testTag = "editor.fade.out",
            onChange = { onEvent(EditorEvent.SetClipFadeOut(block.id, it)) },
        )
    }
}

@Composable
private fun FadeStepper(
    label: String,
    value: Long,
    testTag: String,
    onChange: (Long) -> Unit,
) {
    var current by remember(label, value) { mutableLongStateOf(value.coerceIn(0L, FADE_LIMIT_MS)) }
    Row(
        modifier = Modifier.testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = OrbiterPalette.Muted,
            fontSize = 9.sp,
            modifier = Modifier.width(44.dp),
        )
        StepperButton(
            text = "-",
            onClick = {
                current = (current - FADE_STEP_MS).coerceAtLeast(0L)
                onChange(current)
            },
            testTag = "$testTag.minus",
        )
        Text(
            text = "${current}ms",
            color = optionLabelColor,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(52.dp),
        )
        StepperButton(
            text = "+",
            onClick = {
                current = (current + FADE_STEP_MS).coerceAtMost(FADE_LIMIT_MS)
                onChange(current)
            },
            testTag = "$testTag.plus",
        )
    }
}

@Composable
private fun LayerControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LayerMove.entries.forEach { move ->
            PanelChip(
                label = move.label(),
                selected = false,
                onClick = {
                    if (block.isLayer) {
                        onEvent(EditorEvent.MoveLayerStack(block.id, move))
                    } else {
                        onEvent(EditorEvent.MoveClipLayer(block.id, move))
                    }
                },
                testTag = "editor.layer.${move.name.lowercase()}",
            )
        }
    }
}

private fun LayerMove.label(): String = when (this) {
    LayerMove.RAISE -> "Raise"
    LayerMove.LOWER -> "Lower"
    LayerMove.TO_FRONT -> "To front"
    LayerMove.TO_BACK -> "To back"
}

@Composable
private fun PanelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Text(
        text = label,
        color = if (selected) OrbiterPalette.Accent else optionLabelColor,
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) OrbiterPalette.Accent.copy(alpha = 0.18f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(testTag),
    )
}

@Composable
private fun OptionDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(optionDividerColor),
    )
}

private fun snapSpeed(value: Float): Float =
    (value * 4f).roundToInt().coerceIn(1, 16) / 4f

private fun formatSpeed(value: Float): String {
    val snapped = snapSpeed(value)
    return if (snapped == snapped.toInt().toFloat()) {
        "${snapped.toInt()}×"
    } else {
        String.format(Locale.US, "%.2f×", snapped)
    }
}

private fun formatSeconds(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val seconds = safe / 1_000L
    val tenths = (safe % 1_000L) / 100L
    return "$seconds.${tenths}s"
}

/**
 * The layer's opening motion. A clip has no motion — the reference puts animation on the layer,
 * which is why this row sat disabled while every clip-level control worked.
 */
@Composable
private fun MotionControl(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.orbiter.core.model.LayerMotion.entries.forEach { motion ->
            PanelChip(
                label = motion.label,
                selected = block.layerMotion == motion,
                onClick = { onEvent(SetLayerMotion(block.id, motion)) },
                testTag = "editor.motion.${motion.name.lowercase()}",
            )
        }
    }
}
