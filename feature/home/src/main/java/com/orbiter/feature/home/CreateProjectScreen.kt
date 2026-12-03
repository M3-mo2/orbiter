package com.orbiter.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.ui.theme.OrbiterPalette
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun CreateProjectRoute(
    onClose: () -> Unit,
    onCreated: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateProjectViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.createdProjectId) {
        val projectId = uiState.createdProjectId ?: return@LaunchedEffect
        onCreated(projectId)
        viewModel.onEvent(CreateProjectEvent.NavigationHandled)
    }

    CreateProjectScreen(
        uiState = uiState,
        onEvent = { event ->
            if (event == CreateProjectEvent.Close) {
                onClose()
            } else {
                viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProjectScreen(
    uiState: CreateProjectUiState,
    onEvent: (CreateProjectEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrbiterPalette.Background)
            .testTag("create-project-screen"),
    ) {
        CreateProjectToolbar(
            onClose = { onEvent(CreateProjectEvent.Close) },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = "Name",
                fontSize = 13.sp,
                color = OrbiterPalette.AccentMuted,
            )
            Spacer(modifier = Modifier.height(8.dp))
            BasicTextField(
                value = uiState.name,
                onValueChange = { onEvent(CreateProjectEvent.SetName(it)) },
                singleLine = true,
                textStyle = TextStyle(
                    color = OrbiterPalette.OnBackground,
                    fontSize = 16.sp,
                ),
                cursorBrush = SolidColor(OrbiterPalette.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(OrbiterPalette.Surface)
                    .padding(horizontal = 12.dp)
                    .focusRequester(focusRequester)
                    .testTag("project-name-field"),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (uiState.name.isEmpty()) {
                            Text(
                                text = "Project name",
                                fontSize = 16.sp,
                                color = OrbiterPalette.Muted,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Aspect ratio",
                fontSize = 13.sp,
                color = OrbiterPalette.AccentMuted,
            )
            Spacer(modifier = Modifier.height(10.dp))
            AspectRatioPreview(aspectRatio = uiState.aspectRatio)
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AspectRatio.entries.forEach { ratio ->
                    ChoiceChip(
                        label = ratio.label,
                        selected = ratio == uiState.aspectRatio,
                        tag = "ratio-${ratio.label}",
                        onClick = {
                            onEvent(CreateProjectEvent.SelectAspectRatio(ratio))
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEvent(CreateProjectEvent.ToggleAdvanced) }
                    .padding(vertical = 12.dp)
                    .testTag("advanced-toggle"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Advanced",
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OrbiterPalette.OnBackground,
                )
                Text(
                    text = if (uiState.advancedExpanded) "\u2212" else "+",
                    fontSize = 20.sp,
                    color = OrbiterPalette.Accent,
                )
            }
            AnimatedVisibility(
                visible = uiState.advancedExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Crop mode",
                        fontSize = 13.sp,
                        color = OrbiterPalette.AccentMuted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ImageFit.entries.forEach { fit ->
                            ChoiceChip(
                                label = fit.label(),
                                selected = fit == uiState.imageFit,
                                tag = "crop-${fit.name.lowercase()}",
                                onClick = {
                                    onEvent(CreateProjectEvent.SelectImageFit(fit))
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    DurationSlider(
                        label = "Length",
                        valueMs = uiState.defaultPhotoDurationMs,
                        valueRange = 500f..10_000f,
                        onValueChange = {
                            onEvent(CreateProjectEvent.SetPhotoDuration(it))
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DurationSlider(
                        label = "Transition length",
                        valueMs = uiState.defaultTransitionMs,
                        valueRange = 0f..5_000f,
                        onValueChange = {
                            onEvent(CreateProjectEvent.SetTransitionDuration(it))
                        },
                    )
                }
            }
        }
        Button(
            onClick = { onEvent(CreateProjectEvent.Create) },
            enabled = !uiState.isCreating,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("create-project-button"),
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OrbiterPalette.Accent,
                contentColor = OrbiterPalette.OnAccent,
                disabledContainerColor = OrbiterPalette.Selected,
                disabledContentColor = OrbiterPalette.Muted,
            ),
        ) {
            Text(
                text = if (uiState.isCreating) "Creating" else "Create",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun CreateProjectToolbar(onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(OrbiterPalette.Surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = OrbiterPalette.OnBackground,
            )
        }
        Text(
            text = "New project",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = OrbiterPalette.OnBackground,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) OrbiterPalette.Accent else OrbiterPalette.Unselected)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (selected) OrbiterPalette.OnAccent else OrbiterPalette.OnBackground,
        )
    }
}

@Composable
private fun AspectRatioPreview(aspectRatio: AspectRatio) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OrbiterPalette.Surface),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ratio = aspectRatio.value
            var frameWidth = maxWidth
            var frameHeight = frameWidth / ratio
            if (frameHeight > maxHeight) {
                frameHeight = maxHeight
                frameWidth = frameHeight * ratio
            }
            Box(
                modifier = Modifier
                    .size(frameWidth, frameHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(OrbiterPalette.Elevated)
                    .border(
                        width = 1.dp,
                        color = OrbiterPalette.AccentMuted,
                        shape = RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}

@Composable
private fun DurationSlider(
    label: String,
    valueMs: Long,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = OrbiterPalette.AccentMuted,
            )
            Text(
                text = formatDuration(valueMs),
                fontSize = 13.sp,
                color = OrbiterPalette.OnBackground,
            )
        }
        Slider(
            value = valueMs.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { onValueChange(it.roundToLong()) },
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = OrbiterPalette.Accent,
                activeTrackColor = OrbiterPalette.Accent,
                inactiveTrackColor = OrbiterPalette.Selected,
            ),
        )
    }
}

private fun ImageFit.label(): String = when (this) {
    ImageFit.FIT -> "Fit"
    ImageFit.FILL -> "Fill"
    ImageFit.RANDOM -> "Random"
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs / 1000f
    return if (durationMs % 1_000L == 0L) {
        "${durationMs / 1_000L} s"
    } else {
        String.format(Locale.US, "%.1f s", seconds)
    }
}
