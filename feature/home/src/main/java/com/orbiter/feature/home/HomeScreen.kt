package com.orbiter.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import com.orbiter.core.ui.theme.OrbiterTheme

@Composable
fun HomeRoute(
    onOpenProject: (String) -> Unit,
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
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEvent(HomeEvent.NewProject) },
                icon = {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = { Text(text = "New project") },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            HomeHeader()
            when {
                uiState.isLoading -> LoadingState()
                uiState.projects.isEmpty() -> EmptyState()
                else -> ProjectGrid(
                    projects = uiState.projects,
                    onOpen = { onEvent(HomeEvent.OpenProject(it)) },
                    onLongPress = { onEvent(HomeEvent.LongPressProject(it)) },
                )
            }
        }
    }

    uiState.dialog?.let { dialog ->
        when (dialog) {
            is HomeDialog.Actions -> AlertDialog(
                onDismissRequest = { onEvent(HomeEvent.DismissDialog) },
                title = { Text(text = dialog.name) },
                text = { Text(text = "What would you like to do with this project?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onEvent(HomeEvent.StartRename(dialog.projectId, dialog.name))
                        },
                    ) {
                        Text(text = "Rename")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onEvent(HomeEvent.StartDelete(dialog.projectId, dialog.name))
                        },
                    ) {
                        Text(text = "Delete")
                    }
                },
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp),
    ) {
        Text(
            text = "ORBITER",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Projects",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "ORBITER",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Your next story starts on a blank timeline.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProjectGrid(
    projects: List<Project>,
    onOpen: (String) -> Unit,
    onLongPress: (Project) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(projects, key = { it.id }) { project ->
            ProjectCard(
                project = project,
                onClick = { onOpen(project.id) },
                onLongClick = { onLongPress(project) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectCard(
    project: Project,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(project.aspectRatio.value)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "ORBITER",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${formatDuration(project.durationMs)}  |  ${clipLabel(project.clipCount)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
