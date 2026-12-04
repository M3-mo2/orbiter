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
import com.orbiter.feature.editor.PreviewPlayRoute
import com.orbiter.feature.home.CreateProjectRoute
import com.orbiter.feature.home.HomeRoute
import com.orbiter.feature.home.SettingsRoute
import com.orbiter.feature.home.HomeTab
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val CREATE = "create"
    const val ME = "me"
    const val EDITOR = "editor/{projectId}?autoOpen={autoOpen}"
    const val PREVIEW_PLAY = "previewPlay/{projectId}"
    const val SETTINGS = "settings"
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
        Column(modifier = Modifier.padding(innerPadding)) {
            CrashBanner()
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize(),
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
                // The reference's HomeScreenActivity opens SettingsActivity from this tab, and
                // every row it can honour is on that screen.
                SettingsRoute(
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Routes.SETTINGS) {
                SettingsRoute(
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.PREVIEW_PLAY,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                PreviewPlayRoute(
                    projectId = entry.arguments?.getString("projectId").orEmpty(),
                    onBack = { navController.popBackStack() },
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

/**
 * The last uncaught exception, with the trace one tap from the clipboard.
 *
 * Shown above every tab because the crash the user reports most often is the one that happens on
 * the way into the editor, and the app is closed by the time they would look for it.
 */
@Composable
private fun CrashBanner() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReports.lastCrash(context)) }
    var expanded by remember { mutableStateOf(false) }
    val copied = LocalClipboardManager.current

    val current = report ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF7B1E22))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("app.crashBanner"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "The app closed unexpectedly",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide" else "Details", color = Color.White, fontSize = 12.sp)
            }
            TextButton(onClick = {
                copied.setText(AnnotatedString(current))
            }) {
                Text("Copy", color = Color.White, fontSize = 12.sp)
            }
            TextButton(onClick = {
                CrashReports.clear(context)
                report = null
            }) {
                Text("Dismiss", color = Color.White, fontSize = 12.sp)
            }
        }
        Text(
            text = CrashReports.summary(current),
            color = Color(0xFFF0D0D0),
            fontSize = 11.sp,
            maxLines = if (expanded) 60 else 2,
            modifier = Modifier.testTag("app.crashBanner.text"),
        )
    }
}
