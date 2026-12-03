package com.orbiter.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.feature.editor.EditorRoute
import com.orbiter.feature.home.CreateProjectRoute
import com.orbiter.feature.home.HomeRoute
import com.orbiter.feature.home.HomeTab

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val CREATE = "create"
    const val ME = "me"
    const val EDITOR = "editor/{projectId}?autoOpen={autoOpen}"
}

private fun routeFor(tab: HomeTab): String = when (tab) {
    HomeTab.HOME -> Routes.HOME
    HomeTab.SEARCH -> Routes.SEARCH
    HomeTab.CREATE -> Routes.CREATE
    HomeTab.ME -> Routes.ME
}

private fun editorRoute(projectId: String, autoOpenMediaPicker: Boolean = false): String =
    "editor/$projectId?autoOpen=$autoOpenMediaPicker"

/**
 * `activity_main.xml`: a bottom navigation bar under a fragment container. Home is the
 * start destination; the editor is the one destination outside the four tabs.
 */
@Composable
fun OrbiterApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = HomeTab.entries.any { routeFor(it) == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                OrbiterBottomBar(
                    currentRoute = currentRoute,
                    onTabSelected = { tab ->
                        navController.navigate(routeFor(tab)) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.HOME) {
                HomeRoute(
                    onOpenProject = { projectId ->
                        navController.navigate(editorRoute(projectId))
                    },
                    onNewProject = {
                        navController.navigate(Routes.CREATE) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(Routes.SEARCH) {
                EmptyTabScreen(
                    title = "Search",
                    message = "Clips, effects and templates will be searchable here.",
                )
            }

            composable(Routes.CREATE) {
                CreateProjectRoute(
                    onClose = { navController.popBackStack() },
                    onCreated = { projectId ->
                        navController.navigate(
                            editorRoute(projectId, autoOpenMediaPicker = true),
                        ) {
                            popUpTo(Routes.HOME)
                        }
                    },
                )
            }

            composable(Routes.ME) {
                EmptyTabScreen(
                    title = "Me",
                    message = "Your account and app settings will live here.",
                )
            }

            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("projectId") { type = NavType.StringType },
                    navArgument("autoOpen") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                ),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId").orEmpty()
                val autoOpen = entry.arguments?.getBoolean("autoOpen") ?: false
                EditorRoute(
                    projectId = projectId,
                    onBack = { navController.popBackStack() },
                    autoOpenMediaPicker = autoOpen,
                )
            }
        }
    }
}

@Composable
private fun OrbiterBottomBar(
    currentRoute: String?,
    onTabSelected: (HomeTab) -> Unit,
) {
    NavigationBar(
        modifier = Modifier.testTag("app.navigation-bar"),
        containerColor = KineMasterColors.km_navy,
    ) {
        HomeTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == routeFor(tab),
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title,
                    )
                },
                label = { Text(text = tab.title) },
            )
        }
    }
}

@Composable
private fun EmptyTabScreen(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("app.empty-tab"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            color = KineMasterColors.km5_w100,
        )
        Text(
            text = message,
            color = KineMasterColors.km5_dg3_w60,
        )
    }
}
