package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.Layer
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.timeline.TimelineTokens
import kotlin.math.roundToInt

/** Measurements quoted from the reference's editor dimens.xml. */
object EditorStructureTokens {
    /** project_editor_action_bars — retained for the legacy horizontal tool row. */
    val actionBarHeight = TimelineTokens.actionBarWidth

    /** editor_option_height — retained for callers of the old tray constants. */
    val optionHeight = TimelineTokens.optionHeightPortrait

    /** editor_option_width — retained for callers of the old tray constants. */
    val optionWidth = TimelineTokens.optionWidth

    /** project_editor_main_preview — the preview container background. */
    val previewBackground = Color(0xFF282A34)

    /** pedit_background_color = km_navy. */
    val optionBackground = OrbiterPalette.Surface
}

/**
 * The options tray. It is a single horizontally scrolling row of 190dp columns, 212dp
 * tall, exactly the reference's shape: a wide, short tray rather than a form.
 */
@Composable
internal fun EditorOptionsPanel(
    activeTool: EditorTool?,
    selectedBlock: TimelineBlock?,
    onEvent: (EditorEvent) -> Unit,
    onPickMedia: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    placement: PanelPlacement = PanelPlacement.BELOW,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EditorStructureTokens.optionBackground)
            .testTag("editor.optionsPanel"),
    ) {
        if (activeTool == EditorTool.LAYER) {
            LayerSheet(
                onEvent = onEvent,
                onPickImage = onPickMedia,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState()),
            ) {
                when (activeTool) {
                    EditorTool.MEDIA_BROWSER -> MediaBrowserColumns(onPickMedia = onPickMedia)
                    EditorTool.LAYER -> Unit
                    EditorTool.AUDIO -> AudioToolColumns(
                        block = selectedBlock,
                        onEvent = onEvent,
                    )
                    EditorTool.REC -> StubColumn(
                        title = "Record voice",
                        message = "Recording needs microphone permission.",
                        action = "Enable microphone",
                    )
                    EditorTool.CAMCORDER -> StubColumn(
                        title = "Camcorder",
                        message = "Camcorder needs a camera to record.",
                        action = "Enable camera",
                    )
                    EditorTool.CAMERA -> StubColumn(
                        title = "Camera",
                        message = "Camera needs a camera to take a photo.",
                        action = "Enable camera",
                    )
                    null -> if (selectedBlock != null) {
                        if (selectedBlock.isLayer) {
                            LayerOptionsColumns(
                                block = selectedBlock,
                                onEvent = onEvent,
                            )
                        } else {
                            ClipOptionsColumns(
                                block = selectedBlock,
                                onEvent = onEvent,
                            )
                        }
                    }
                }
            }
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .testTag("editor.panel.close"),
        ) {
            Text(
                text = "Close",
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun MediaBrowserColumns(onPickMedia: () -> Unit) {
    MediaCategory.entries.forEach { category ->
        PanelColumn(
            modifier = Modifier
                .testTag("editor.category")
                .clickable { },
        ) {
            Text(
                text = category.label,
                color = OrbiterPalette.OnSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Media browser category",
                color = OrbiterPalette.AccentMuted,
                fontSize = 10.sp,
            )
        }
    }
    PanelColumn(
        modifier = Modifier.testTag("editor.media.add"),
        verticalArrangement = Arrangement.Center,
    ) {
        TextButton(onClick = onPickMedia) {
            Text(text = "Add media", color = OrbiterPalette.Accent)
        }
    }
}

@Composable
private fun LayerOptionsColumns(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    PanelColumn(modifier = Modifier.testTag("editor.layer.options")) {
        Text(
            text = "Layer",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Duration",
                color = OrbiterPalette.OnSurface,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${block.durationMs} ms",
                color = OrbiterPalette.AccentMuted,
                fontSize = 12.sp,
            )
        }
        var duration by remember(block.id, block.durationMs) {
            mutableFloatStateOf(block.durationMs.toFloat())
        }
        Slider(
            value = duration,
            valueRange = Layer.MIN_DURATION_MS.toFloat()..maxOf(15_000f, block.durationMs.toFloat(), 200f),
            onValueChange = { duration = it },
            onValueChangeFinished = {
                onEvent(
                    EditorEvent.SetLayerDuration(
                        block.id,
                        duration.roundToInt().toLong(),
                    ),
                )
            },
        )
        if (block.style == TimelineStyle.TEXT) {
            var text by remember(block.id, block.layerText) {
                mutableStateOf(block.layerText)
            }
            BasicTextField(
                value = text,
                onValueChange = {
                    text = it
                    onEvent(EditorEvent.SetLayerText(block.id, it))
                },
                singleLine = false,
                textStyle = TextStyle(
                    color = Color(block.layerColorArgb),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                cursorBrush = SolidColor(OrbiterPalette.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(OrbiterPalette.Surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("editor.layer.options.text"),
            )
            LayerColorRow(
                selected = block.layerColorArgb,
                onSelect = { onEvent(EditorEvent.SetLayerColor(block.id, it)) },
            )
        }
        TextButton(
            onClick = { onEvent(EditorEvent.DeleteLayer(block.id)) },
            modifier = Modifier.testTag("editor.layer.delete"),
        ) {
            Text(text = "Delete", color = OrbiterPalette.Accent, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AudioToolColumns(
    block: TimelineBlock?,
    onEvent: (EditorEvent) -> Unit,
) {
    if (block == null) {
        StubColumn(
            title = "Audio",
            message = "Select a clip to adjust its audio.",
            action = null,
        )
        return
    }
    PanelColumn(modifier = Modifier.testTag("editor.audio.volume")) {
        Text(
            text = "Audio",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        var volume by remember(block.id, block.volumePercent) {
            mutableFloatStateOf(block.volumePercent.toFloat())
        }
        Text(
            text = "Volume ${volume.roundToInt()}%",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Slider(
            value = volume.coerceIn(0f, Clip.MAX_VOLUME_PERCENT.toFloat()),
            valueRange = 0f..Clip.MAX_VOLUME_PERCENT.toFloat(),
            onValueChange = { volume = it },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipVolume(block.id, volume.roundToInt()))
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Mute",
                color = OrbiterPalette.OnSurface,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = block.isMuted,
                onCheckedChange = { onEvent(EditorEvent.SetClipMuted(block.id, it)) },
            )
        }
    }
    PanelColumn(modifier = Modifier.testTag("editor.audio.fade")) {
        Text(
            text = "Fade",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        var fadeIn by remember(block.id, block.fadeInMs) {
            mutableFloatStateOf(block.fadeInMs.toFloat())
        }
        Text(
            text = "In ${fadeIn.roundToInt()} ms",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Slider(
            value = fadeIn.coerceIn(0f, Clip.MAX_FADE_MS.toFloat()),
            valueRange = 0f..Clip.MAX_FADE_MS.toFloat(),
            onValueChange = { fadeIn = it },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipFadeIn(block.id, fadeIn.roundToInt().toLong()))
            },
        )
        var fadeOut by remember(block.id, block.fadeOutMs) {
            mutableFloatStateOf(block.fadeOutMs.toFloat())
        }
        Text(
            text = "Out ${fadeOut.roundToInt()} ms",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Slider(
            value = fadeOut.coerceIn(0f, Clip.MAX_FADE_MS.toFloat()),
            valueRange = 0f..Clip.MAX_FADE_MS.toFloat(),
            onValueChange = { fadeOut = it },
            onValueChangeFinished = {
                onEvent(EditorEvent.SetClipFadeOut(block.id, fadeOut.roundToInt().toLong()))
            },
        )
    }
}

@Composable
private fun ClipOptionsColumns(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    ClipOption.entries.forEach { option ->
        PanelColumn(modifier = Modifier.testTag("editor.clipOption")) {
            Text(
                text = option.label,
                color = OrbiterPalette.OnSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            when (option) {
                ClipOption.EFFECT -> EffectsSheetModel.effects.take(4).forEach { effect ->
                    OptionChip(
                        label = effect.label,
                        selected = block.effect?.type == effect.type,
                        onClick = {
                            onEvent(
                                EditorEvent.ApplyClipEffect(
                                    block.id,
                                    EffectSpec(effect.type, 0.5f),
                                ),
                            )
                        },
                    )
                }
                ClipOption.TRANSITION -> EffectsSheetModel.transitions.forEach { transition ->
                    OptionChip(
                        label = transition.label,
                        selected = block.transition == transition.type,
                        onClick = {
                            onEvent(EditorEvent.ApplyTransition(block.id, transition.type))
                        },
                    )
                }
                ClipOption.SPEED -> listOf(0.5f, 1f, 1.5f, 2f).forEach { speed ->
                    OptionChip(
                        label = if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x",
                        selected = block.speed == speed,
                        onClick = { onEvent(EditorEvent.SetClipSpeed(block.id, speed)) },
                    )
                }
                ClipOption.CROP -> listOf("Free", "1:1", "16:9", "9:16").forEach { ratio ->
                    OptionChip(
                        label = ratio,
                        selected = false,
                        onClick = { },
                    )
                }
                ClipOption.MIX -> {
                    var volume by remember(block.id, block.volumePercent) {
                        mutableFloatStateOf(block.volumePercent.toFloat())
                    }
                    Text(
                        text = "Volume ${volume.roundToInt()}%",
                        color = OrbiterPalette.OnSurface,
                        fontSize = 12.sp,
                    )
                    Slider(
                        value = volume.coerceIn(0f, Clip.MAX_VOLUME_PERCENT.toFloat()),
                        valueRange = 0f..Clip.MAX_VOLUME_PERCENT.toFloat(),
                        onValueChange = { volume = it },
                        onValueChangeFinished = {
                            onEvent(EditorEvent.SetClipVolume(block.id, volume.roundToInt()))
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Mute",
                            color = OrbiterPalette.OnSurface,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = block.isMuted,
                            onCheckedChange = {
                                onEvent(EditorEvent.SetClipMuted(block.id, it))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StubColumn(
    title: String,
    message: String,
    action: String?,
) {
    PanelColumn(modifier = Modifier.testTag("editor.tool.stub")) {
        Text(
            text = title,
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = message,
            color = OrbiterPalette.AccentMuted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (action != null) {
            TextButton(onClick = { }) {
                Text(text = action, color = OrbiterPalette.Accent, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PanelColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(6.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .width(TimelineTokens.optionWidth)
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) OrbiterPalette.Accent.copy(alpha = 0.18f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}
