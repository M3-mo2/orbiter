package com.orbiter.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.model.Project
import com.orbiter.core.ui.component.OrbiterButton
import com.orbiter.core.ui.theme.KineMasterColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Measurements read out of `home_screen_project_list.xml` and `item_home_project_list.xml`. */
object HomeTokens {
    val HeaderHeight = 44.dp
    val GuideHeight = 88.dp
    val CardWidth = 132.dp
    val CardHeight = 102.dp
    val CardGap = 8.dp
    val CardCorner = 8.dp
    val ProjectNameSize = 12.sp
    val RelativeTimeSize = 10.sp
    val HeaderTitleSize = 16.sp
}

@Composable
fun HomeRoute(
    onOpenProject: (String) -> Unit,
    onNewProject: () -> Unit,
    onSeeAll: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.navigateToProjectId) {
        val projectId = uiState.navigateToProjectId ?: return@LaunchedEffect
        onOpenProject(projectId)
        viewModel.onEvent(HomeEvent.NavigationHandled)
    }

    HomeScreen(
        uiState = uiState,
        onEvent = { event ->
            when (event) {
                HomeEvent.NewProject -> onNewProject()
                HomeEvent.SeeAll -> onSeeAll()
                else -> viewModel.onEvent(event)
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KineMasterColors.km_navy),
    ) {
        ProjectListHeader(onSeeAll = { onEvent(HomeEvent.SeeAll) })

        when {
            uiState.isLoading -> LoadingState(modifier = Modifier.weight(1f))
            uiState.projects.isEmpty() -> {
                NoProjectGuide()
                Spacer(modifier = Modifier.weight(1f))
            }

            else -> {
                ProjectList(
                    projects = uiState.projects,
                    onOpen = { onEvent(HomeEvent.OpenProject(it)) },
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        OrbiterButton(
            text = "Create New",
            onClick = { onEvent(HomeEvent.NewProject) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .testTag("home.create-new"),
        )
    }
}

@Composable
private fun ProjectListHeader(onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HomeTokens.HeaderHeight)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "My Projects",
            modifier = Modifier
                .weight(1f)
                .testTag("home.header"),
            fontSize = HomeTokens.HeaderTitleSize,
            fontWeight = FontWeight.Medium,
            color = KineMasterColors.km5_w100,
            maxLines = 1,
        )
        Text(
            text = "See All",
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onSeeAll)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("home.see-all"),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = KineMasterColors.km5_red2,
        )
    }
}

@Composable
private fun ProjectList(
    projects: List<Project>,
    onOpen: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home.project-list"),
        horizontalArrangement = Arrangement.spacedBy(HomeTokens.CardGap),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(items = projects, key = { it.id }) { project ->
            ProjectCard(project = project, onClick = { onOpen(project.id) })
        }
    }
}

@Composable
private fun ProjectCard(project: Project, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(HomeTokens.CardWidth)
            .height(HomeTokens.CardHeight)
            .testTag("project-card")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HomeTokens.CardCorner),
        colors = CardDefaults.cardColors(containerColor = KineMasterColors.km_slate_dark),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home.project-card")
                .background(
                    Brush.linearGradient(
                        listOf(
                            KineMasterColors.km_slate_medium,
                            KineMasterColors.km5_dg2,
                        ),
                    ),
                ),
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = Color(0x66FFFFFF),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            1f to Color(0xD9000000),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
            ) {
                Text(
                    text = project.name,
                    fontSize = HomeTokens.ProjectNameSize,
                    fontWeight = FontWeight.Medium,
                    color = KineMasterColors.km_white,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = relativeTimeLabel(project.updatedAt),
                    fontSize = HomeTokens.RelativeTimeSize,
                    color = KineMasterColors.km5_dg3_w60,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NoProjectGuide() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(HomeTokens.GuideHeight)
            .padding(horizontal = 24.dp)
            .testTag("home.guide"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = KineMasterColors.km5_dg3_w60,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = "Tap the Create New button to start editing!",
            fontSize = 13.sp,
            color = KineMasterColors.km5_dg3_w60,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = KineMasterColors.km5_red2)
    }
}

internal fun relativeTimeLabel(
    timestamp: Long,
    now: Long = System.currentTimeMillis(),
): String {
    if (timestamp <= 0L) return ""
    val elapsed = (now - timestamp).coerceAtLeast(0L)
    val minutes = elapsed / 60_000L
    val hours = elapsed / 3_600_000L
    val days = elapsed / 86_400_000L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        days < 7L -> "${days}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}
