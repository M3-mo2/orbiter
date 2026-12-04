package com.orbiter.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The Settings route.
 *
 * The row set is deliberately short: the reference's `preferences.xml` also lists Terms of
 * Service, Privacy Policy, Open Source Licenses, Follow KineMaster, More Apps and Device
 * performance information, and this app has no destination for any of them. They are absent
 * rather than present-and-inert.
 */
@Composable
fun SettingsRoute(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsScreen(
        versionName = versionName,
        projectCount = state.projectCount,
        onResetApp = viewModel::resetApp,
        onBack = onBack,
        modifier = modifier,
    )
}
