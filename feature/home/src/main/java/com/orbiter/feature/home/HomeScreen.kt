package com.orbiter.feature.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.theme.OrbiterTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun HomeRoute(
    onOpenProject: (String) -> Unit,
    onNewProject: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.navigateToProjectId) {
        val projectId = uiState.navigateToProjectId
        if (projectId != null) {
            onOpenProject(projectId)
            viewModel.onEvent(HomeEvent.NavigationHandled)
        }
    }

    HomeScreen(
        uiState = uiState,
        onEvent = { event ->
            if (event == HomeEvent.NewProject) {
                onNewProject()
            } else {
                viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "home-fade",
    )
    val slide by animateDpAsState(
        targetValue = if (entered) 0.dp else 20.dp,
        animationSpec = tween(durationMillis = 200),
        label = "home-slide",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbiterPalette.Background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha
                    translationY = slide.toPx()
                }
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 32.dp),
        ) {
            HomeHeader()
            Spacer(modifier = Modifier.height(8.dp))
            HomeMenuRow(onEvent = onEvent)
            Spacer(modifier = Modifier.height(4.dp))
            PrimaryActionCard(onClick = { onEvent(HomeEvent.NewProject) })
            Spacer(modifier = Modifier.height(8.dp))

            when {
                uiState.isLoading -> LoadingState()
                uiState.projects.isEmpty() -> EmptyStateCard(
                    onNewProject = { onEvent(HomeEvent.NewProject) },
                )

                else -> {
                    val sections = listOf(
                        HomeSectionData(
                            title = "Recent projects",
                            icon = Icons.Default.Star,
                            projects = uiState.projects.take(3),
                            cardTag = "recent-project-card",
                        ),
                        HomeSectionData(
                            title = "Projects",
                            icon = Icons.Default.Home,
                            projects = uiState.projects,
                            cardTag = "project-card",
                        ),
                    )
                    sections.forEachIndexed { index, section ->
                        StaggeredSection(index = index) {
                            ProjectSection(
                                section = section,
                                onOpen = { onEvent(HomeEvent.OpenProject(it)) },
                                onLongPress = { onEvent(HomeEvent.LongPressProject(it)) },
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.dialog?.let { dialog ->
        when (dialog) {
            is HomeDialog.Actions -> ProjectActionsDialog(
                dialog = dialog,
                onDismiss = { onEvent(HomeEvent.DismissDialog) },
                onRename = { onEvent(HomeEvent.StartRename(dialog.projectId, dialog.name)) },
                onDuplicate = { onEvent(HomeEvent.DuplicateProject(dialog.projectId)) },
                onDelete = { onEvent(HomeEvent.StartDelete(dialog.projectId, dialog.name)) },
            )

            is HomeDialog.Rename -> RenameDialog(
                dialog = dialog,
                onDismiss = { onEvent(HomeEvent.DismissDialog) },
                onConfirm = { onEvent(HomeEvent.ConfirmRename(dialog.projectId, it)) },
            )

            is HomeDialog.Delete -> AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                title = { Text(text = "Delete project?") },
                text = {
                    Text(
                        text = "\"${dialog.name}\" and every clip inside it will be removed. " +
                            "This cannot be undone.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { onEvent(HomeEvent.ConfirmDelete(dialog.projectId)) },
                    ) {
                        Text(text = "Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(HomeEvent.DismissDialog) }) {
                        Text(text = "Cancel")
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerLogo(modifier = Modifier.weight(1f))
        IconButton(onClick = {}) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = OrbiterPalette.OnBackground,
            )
        }
        IconButton(onClick = {}) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = OrbiterPalette.OnBackground,
            )
        }
    }
}

@Composable
private fun ShimmerLogo(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "logo-shimmer")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "logo-shimmer-value",
    )

    Text(
        text = "ORBITER",
        modifier = modifier.graphicsLayer {
            alpha = 0.72f + 0.28f * shimmer
            scaleX = 1f + 0.015f * shimmer
            scaleY = 1f + 0.015f * shimmer
        },
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = OrbiterPalette.Accent,
    )
}

@Composable
private fun HomeMenuRow(onEvent: (HomeEvent) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(items = HomeMenuItems, key = { it.label }) { item ->
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { item.event?.let(onEvent) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(OrbiterPalette.Unselected),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = OrbiterPalette.AccentMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.label,
                    fontSize = 11.sp,
                    color = OrbiterPalette.OnBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PrimaryActionCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = pressSpring(),
        label = "primary-card-scale",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = OrbiterPalette.Surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New project",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OrbiterPalette.OnBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Start from a blank timeline",
                    fontSize = 13.sp,
                    color = OrbiterPalette.AccentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(OrbiterPalette.Accent, OrbiterPalette.Selected),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = OrbiterPalette.OnAccent,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun StaggeredSection(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        delay(index * 40L)
        shown = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "section-$index-alpha",
    )
    val slide by animateDpAsState(
        targetValue = if (shown) 0.dp else 16.dp,
        animationSpec = tween(durationMillis = 200),
        label = "section-$index-slide",
    )

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            translationY = slide.toPx()
        },
    ) {
        content()
    }
}

@Composable
private fun ProjectSection(
    section: HomeSectionData,
    onOpen: (String) -> Unit,
    onLongPress: (Project) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(title = section.title, icon = section.icon)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 8.dp),
        ) {
            items(items = section.projects, key = { it.id }) { project ->
                ProjectCard(
                    project = project,
                    tag = section.cardTag,
                    onClick = { onOpen(project.id) },
                    onLongClick = { onLongPress(project) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OrbiterPalette.Accent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = OrbiterPalette.OnBackground,
        )
        Text(
            text = "See all",
            fontSize = 12.sp,
            color = OrbiterPalette.AccentMuted,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectCard(
    project: Project,
    tag: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = pressSpring(),
        label = "project-card-scale-${project.id}",
    )

    Column(
        modifier = Modifier
            .width(168.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag(tag)
            .padding(bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(OrbiterPalette.Elevated, OrbiterPalette.Selected),
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = clipLabel(project.clipCount),
                    fontSize = 10.sp,
                    color = OrbiterPalette.OnBackground,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = project.name,
            fontSize = 13.sp,
            color = OrbiterPalette.OnBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${formatDuration(project.durationMs)} · ${formatDate(project.updatedAt)}",
            fontSize = 11.sp,
            color = OrbiterPalette.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyStateCard(onNewProject: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = OrbiterPalette.Surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(OrbiterPalette.Unselected),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    tint = OrbiterPalette.AccentMuted,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Nothing here yet",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = OrbiterPalette.OnBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your projects will appear here once you create one.",
                fontSize = 13.sp,
                color = OrbiterPalette.Muted,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onNewProject) {
                Text(text = "New project")
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = OrbiterPalette.Accent)
    }
}

@Composable
private fun ProjectActionsDialog(
    dialog: HomeDialog.Actions,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = dialog.name) },
        text = {
            Column {
                Text(text = "What would you like to do with this project?")
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onRename) {
                    Text(text = "Rename")
                }
                TextButton(onClick = onDuplicate) {
                    Text(text = "Duplicate")
                }
                TextButton(onClick = onDelete) {
                    Text(text = "Delete")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun RenameDialog(
    dialog: HomeDialog.Rename,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable(dialog.projectId) { mutableStateOf(dialog.currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Rename project") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(text = "Name") },
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name) },
            ) {
                Text(text = "Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

private fun pressSpring() = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = 2_000f,
    visibilityThreshold = 0.001f,
)

private fun clipLabel(clipCount: Int): String = when (clipCount) {
    1 -> "1 clip"
    else -> "$clipCount clips"
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

private fun formatDate(timestamp: Long): String {
    if (timestamp <= 0L) return "No date"
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
}

private data class HomeMenuItem(
    val label: String,
    val icon: ImageVector,
    val event: HomeEvent?,
)

private data class HomeSectionData(
    val title: String,
    val icon: ImageVector,
    val projects: List<Project>,
    val cardTag: String,
)

private val HomeMenuItems = listOf(
    HomeMenuItem("New project", Icons.Default.Add, HomeEvent.NewProject),
    HomeMenuItem("Tutorials", Icons.Default.PlayArrow, null),
    HomeMenuItem("Assets", Icons.Default.Star, null),
    HomeMenuItem("Settings", Icons.Default.Settings, null),
    HomeMenuItem("Help", Icons.Default.Info, null),
    HomeMenuItem("About", Icons.Default.Person, null),
)

@Preview
@Composable
private fun HomeScreenPreview() {
    OrbiterTheme {
        HomeScreen(
            uiState = HomeUiState(
                isLoading = false,
                projects = listOf(
                    Project(
                        id = "1",
                        name = "Weekend cut",
                        createdAt = 0L,
                        updatedAt = 0L,
                        durationMs = 42_000L,
                        aspectRatio = AspectRatio.RATIO_16_9,
                        clipCount = 3,
                    ),
                    Project(
                        id = "2",
                        name = "Project 2",
                        createdAt = 0L,
                        updatedAt = 0L,
                        durationMs = 0L,
                        aspectRatio = AspectRatio.RATIO_9_16,
                        clipCount = 0,
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
