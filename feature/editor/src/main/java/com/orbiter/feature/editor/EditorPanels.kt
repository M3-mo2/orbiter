package com.orbiter.feature.editor

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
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
    aspectRatio: AspectRatio = AspectRatio.RATIO_16_9,
    playheadMs: Long = 0L,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EditorStructureTokens.optionBackground)
            .testTag("editor.optionsPanel"),
    ) {
        if (activeTool == null) {
            if (selectedBlock == null) {
                ProjectOptionsPanel(
                    aspectRatio = aspectRatio,
                    onEvent = onEvent,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (selectedBlock.isLayer) {
                LayerOptionsColumns(
                    block = selectedBlock,
                    onEvent = onEvent,
                )
            } else {
                ClipOptionsPanel(
                    block = selectedBlock,
                    aspectRatio = aspectRatio,
                    playheadMs = playheadMs,
                    onEvent = onEvent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState()),
            ) {
                when (activeTool) {
                    EditorTool.MEDIA_BROWSER -> Unit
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
                    EditorTool.LAYER,
                    null -> Unit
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
private fun LayerOptionsColumns(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    PanelColumn(
        modifier = Modifier
            .testTag("editor.layer.options")
            .verticalScroll(rememberScrollState()),
    ) {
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
            // The caret starts at the end: a field that opens with the caret before existing
            // text types into the wrong place, which is what the render test caught.
            var text by remember(block.id, block.layerText) {
                mutableStateOf(
                    TextFieldValue(
                        text = block.layerText,
                        selection = TextRange(block.layerText.length),
                    ),
                )
            }
            var sizeSp by remember(block.id, block.layerFontSizeSp) {
                mutableFloatStateOf(block.layerFontSizeSp)
            }
            var appliedToAll by remember(block.id) { mutableStateOf(false) }
            // The tag and the height go on a container, not on the field: a BasicTextField
            // reports the height of its text run, not the height it was given, so a tag on the
            // field measures 26 dp while the box the user sees is 44.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OrbiterPalette.Surface)
                    // The tag must come before the padding: a modifier chain runs outside in,
                    // so a tag placed after 9 dp of vertical padding reports 26 dp, not 44.
                    .testTag("editor.layer.options.textBox")
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = androidx.compose.ui.Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onEvent(EditorEvent.SetLayerText(block.id, it.text))
                    },
                    singleLine = false,
                    textStyle = TextStyle(
                        color = Color(block.layerColorArgb),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        // The chosen family is visible while editing, not only after a render:
                        // a picker whose effect cannot be seen is a picker nobody trusts.
                        fontFamily = FontFamily(OrbiterFonts.typefaceFor(block.layerFontFamily, LocalContext.current)),
                    ),
                    cursorBrush = SolidColor(OrbiterPalette.Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor.layer.options.text"),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEvent(OpenFullScreenInput) }
                    .padding(vertical = 10.dp)
                    .testTag("editor.layer.options.expand"),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    // The reference's own string for the long-text affordance.
                    text = "Type in full screen",
                    color = OrbiterPalette.Muted,
                    fontSize = 9.sp,
                )
                Text(
                    text = "↗",
                    color = OrbiterPalette.Accent,
                    fontSize = 13.sp,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEvent(OpenFontBrowser) }
                    .padding(vertical = 10.dp)
                    .testTag("editor.layer.options.fontRow"),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Font",
                    color = OrbiterPalette.Muted,
                    fontSize = 9.sp,
                )
                Text(
                    // The family's own label, so the row says what the layer currently draws in.
                    text = block.layerFontFamily.ifBlank { "Default" }
                        .let { name -> OrbiterFonts.available(LocalContext.current).firstOrNull { it.family == name }?.label ?: name },
                    fontFamily = FontFamily(OrbiterFonts.typefaceFor(block.layerFontFamily, LocalContext.current)),
                    color = OrbiterPalette.OnSurface,
                    fontSize = 13.sp,
                    modifier = Modifier.testTag("editor.layer.options.fontValue"),
                )
            }
            TextButton(
                onClick = {
                    onEvent(ApplyTextStyleToAll(block.id))
                    appliedToAll = true
                },
                modifier = Modifier.testTag("editor.layer.options.applyAll"),
            ) {
                Text(
                    text = "Apply to All",
                    color = OrbiterPalette.Accent,
                    fontSize = 12.sp,
                )
            }
            if (appliedToAll) {
                Text(
                    text = APPLIED_TO_ALL_TEXT_LAYERS,
                    color = OrbiterPalette.AccentMuted,
                    fontSize = 11.sp,
                )
            }
            LayerColorRow(
                selected = block.layerColorArgb,
                onSelect = { onEvent(EditorEvent.SetLayerColor(block.id, it)) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Font",
                    color = OrbiterPalette.OnSurface,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Default",
                    color = OrbiterPalette.AccentMuted,
                    fontSize = 12.sp,
                )
            }
            Text(
                text = "Size ${sizeSp.roundToInt()} sp",
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
            )
            Slider(
                value = sizeSp,
                valueRange = 8f..96f,
                onValueChange = { sizeSp = it },
                onValueChangeFinished = {
                    onEvent(SetLayerFontSize(block.id, sizeSp))
                },
                modifier = Modifier.testTag("editor.layer.options.fontSize"),
            )
        }
        if (block.style == TimelineStyle.STICKER) {
            var initialStartMs by remember(block.id) {
                mutableStateOf(block.startMs)
            }
            StickerGuidePanel(moved = block.startMs != initialStartMs)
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
