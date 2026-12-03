package com.orbiter.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.ui.component.OrbiterButton
import com.orbiter.core.ui.component.OrbiterTextField
import com.orbiter.core.ui.component.OrbiterToolbar
import com.orbiter.core.ui.theme.KineMasterColors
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
        OrbiterToolbar(
            title = "Create New",
            leadingIcon = Icons.Default.Close,
            onLeadingClick = { onEvent(CreateProjectEvent.Close) },
            modifier = Modifier.testTag("create.toolbar"),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = "New Project",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = KineMasterColors.km5_w100,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OrbiterTextField(
                value = uiState.name,
                onValueChange = { onEvent(CreateProjectEvent.SetName(it)) },
                hint = "Project name",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .focusRequester(focusRequester)
                    .testTag("project-name-field"),
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Aspect Ratio",
                fontSize = 13.sp,
                color = KineMasterColors.km5_dg3_w60,
            )
            Spacer(modifier = Modifier.height(10.dp))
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
                    color = KineMasterColors.km5_w100,
                )
                Text(
                    text = if (uiState.advancedExpanded) "\u2212" else "+",
                    fontSize = 20.sp,
                    color = KineMasterColors.km5_red2,
                )
            }
            AnimatedVisibility(
                visible = uiState.advancedExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Crop Setting",
                        fontSize = 13.sp,
                        color = KineMasterColors.km5_dg3_w60,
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
                    DurationRow(
                        label = "Photo Duration",
                        valueMs = uiState.defaultPhotoDurationMs,
                    )
                    DurationSlider(
                        valueMs = uiState.defaultPhotoDurationMs,
                        valueRange = 500f..10_000f,
                        onValueChange = {
                            onEvent(CreateProjectEvent.SetPhotoDuration(it))
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DurationRow(
                        label = "Transition Duration",
                        valueMs = uiState.defaultTransitionMs,
                    )
                    DurationSlider(
                        valueMs = uiState.defaultTransitionMs,
                        valueRange = 0f..5_000f,
                        onValueChange = {
                            onEvent(CreateProjectEvent.SetTransitionDuration(it))
                        },
                    )
                }
            }
        }
        OrbiterButton(
            text = "Create New",
            onClick = { onEvent(CreateProjectEvent.Create) },
            enabled = !uiState.isCreating,
            loading = uiState.isCreating,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("create-project-button"),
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
private fun DurationRow(label: String, valueMs: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = KineMasterColors.km5_dg3_w60,
        )
        Text(
            text = formatDuration(valueMs),
            fontSize = 13.sp,
            color = KineMasterColors.km5_e4e5e7,
        )
    }
}

@Composable
private fun DurationSlider(
    valueMs: Long,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Long) -> Unit,
) {
    Slider(
        value = valueMs.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = { onValueChange(it.roundToLong()) },
        valueRange = valueRange,
        colors = SliderDefaults.colors(
            thumbColor = KineMasterColors.km5_red2,
            activeTrackColor = KineMasterColors.km5_red2,
            inactiveTrackColor = KineMasterColors.km5_dg1,
        ),
    )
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
