package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Clip
import com.orbiter.core.ui.theme.OrbiterPalette
import kotlin.math.roundToInt

@Composable
internal fun AudioSheet(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onClose: () -> Unit,
) {
    val selected = uiState.tracks
        .asSequence()
        .flatMap { it.blocks.asSequence() }
        .firstOrNull { it.id == uiState.selectedClipId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Audio",
                color = OrbiterPalette.OnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) {
                Text(text = "Done", color = OrbiterPalette.Accent)
            }
        }
        if (selected == null || !selected.editable) {
            Text(
                text = "Select a clip to adjust its audio.",
                color = OrbiterPalette.AccentMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            return@Column
        }

        var volume by remember(selected.id, selected.volumePercent) {
            mutableFloatStateOf(selected.volumePercent.toFloat())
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
                onEvent(
                    EditorEvent.SetClipVolume(selected.id, volume.roundToInt()),
                )
            },
        )

        var fadeIn by remember(selected.id, selected.fadeInMs) {
            mutableFloatStateOf(selected.fadeInMs.toFloat())
        }
        Text(
            text = "Fade in ${fadeIn.roundToInt()} ms",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Slider(
            value = fadeIn.coerceIn(0f, Clip.MAX_FADE_MS.toFloat()),
            valueRange = 0f..Clip.MAX_FADE_MS.toFloat(),
            onValueChange = { fadeIn = it },
            onValueChangeFinished = {
                onEvent(
                    EditorEvent.SetClipFadeIn(selected.id, fadeIn.roundToInt().toLong()),
                )
            },
        )

        var fadeOut by remember(selected.id, selected.fadeOutMs) {
            mutableFloatStateOf(selected.fadeOutMs.toFloat())
        }
        Text(
            text = "Fade out ${fadeOut.roundToInt()} ms",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Slider(
            value = fadeOut.coerceIn(0f, Clip.MAX_FADE_MS.toFloat()),
            valueRange = 0f..Clip.MAX_FADE_MS.toFloat(),
            onValueChange = { fadeOut = it },
            onValueChangeFinished = {
                onEvent(
                    EditorEvent.SetClipFadeOut(selected.id, fadeOut.roundToInt().toLong()),
                )
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Mute",
                color = OrbiterPalette.OnSurface,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = selected.isMuted,
                onCheckedChange = { muted ->
                    onEvent(EditorEvent.SetClipMuted(selected.id, muted))
                },
            )
        }
    }
}
