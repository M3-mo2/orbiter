package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.ui.theme.OrbiterPalette
import kotlin.math.roundToInt

@Composable
internal fun EffectsSheet(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    initialTab: EffectsTab,
    onClose: () -> Unit,
) {
    var tab by remember { mutableStateOf(initialTab) }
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
                text = "Effects",
                color = OrbiterPalette.OnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) {
                Text(text = "Done", color = OrbiterPalette.Accent)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EffectsTab.entries.forEach { option ->
                TextButton(onClick = { tab = option }) {
                    Text(
                        text = option.label,
                        color = if (tab == option) OrbiterPalette.Accent
                        else OrbiterPalette.OnSurface,
                        fontSize = 12.sp,
                        fontWeight = if (tab == option) FontWeight.SemiBold
                        else FontWeight.Normal,
                    )
                }
            }
        }
        if (selected == null || !selected.editable) {
            Text(
                text = "Select a clip to apply an effect.",
                color = OrbiterPalette.AccentMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            when (tab) {
                EffectsTab.EFFECT -> EffectTab(block = selected, onEvent = onEvent)
                EffectsTab.BLEND -> BlendTab(block = selected, onEvent = onEvent)
                EffectsTab.TRANSITION -> TransitionTab(block = selected, onEvent = onEvent)
            }
        }
    }
}

@Composable
private fun EffectTab(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var intensity by remember(block.id, block.effect?.type) {
        mutableFloatStateOf(block.effect?.intensity?.coerceIn(0f, 1f) ?: 0.5f)
    }
    Text(
        text = "Intensity ${(intensity * 100).roundToInt()}",
        color = OrbiterPalette.OnSurface,
        fontSize = 12.sp,
    )
    Slider(
        value = intensity,
        onValueChange = { intensity = it.coerceIn(0f, 1f) },
        onValueChangeFinished = {
            block.effect?.let { current ->
                onEvent(
                    EditorEvent.ApplyClipEffect(
                        block.id,
                        current.copy(intensity = intensity),
                    ),
                )
            }
        },
    )
    EffectsSheetModel.effects.forEach { option ->
        OptionRow(
            label = option.label,
            selected = block.effect?.type == option.type,
            onClick = {
                onEvent(
                    EditorEvent.ApplyClipEffect(
                        block.id,
                        EffectSpec(option.type, intensity),
                    ),
                )
            },
        )
    }
}

@Composable
private fun BlendTab(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    var opacity by remember(block.id) {
        mutableFloatStateOf(block.opacity.coerceIn(0f, 1f))
    }
    Text(
        text = "Opacity ${(opacity * 100).roundToInt()}",
        color = OrbiterPalette.OnSurface,
        fontSize = 12.sp,
    )
    Slider(
        value = opacity,
        onValueChange = { opacity = it.coerceIn(0f, 1f) },
        onValueChangeFinished = {
            onEvent(EditorEvent.SetClipOpacity(block.id, opacity))
        },
    )
    EffectsSheetModel.blends.forEach { blend ->
        OptionRow(
            label = blend.displayName(),
            selected = block.blend == blend,
            onClick = { onEvent(EditorEvent.SetClipBlend(block.id, blend)) },
        )
    }
}

@Composable
private fun TransitionTab(
    block: TimelineBlock,
    onEvent: (EditorEvent) -> Unit,
) {
    OptionRow(
        label = "None",
        selected = block.transition == null,
        onClick = { onEvent(EditorEvent.ApplyTransition(block.id, null)) },
    )
    EffectsSheetModel.transitions.forEach { option ->
        OptionRow(
            label = option.label,
            selected = block.transition == option.type,
            supporting = if (option.usesCrossfade) "Falls back to Crossfade" else null,
            onClick = { onEvent(EditorEvent.ApplyTransition(block.id, option.type)) },
        )
    }
}

@Composable
private fun OptionRow(
    label: String,
    selected: Boolean,
    supporting: String? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) OrbiterPalette.Accent.copy(alpha = 0.18f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (supporting != null) {
            Text(
                text = supporting,
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
            )
        }
    }
}
