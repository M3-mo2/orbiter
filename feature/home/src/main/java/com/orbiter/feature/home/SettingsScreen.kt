package com.orbiter.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors

/**
 * Settings.
 *
 * Geometry is measured from `res/layout/activity_settings.xml`: a `KmToolbar` of
 * `@dimen/toolbar_height` (45dip) on `km5_dg6`, with the list below it on the same colour.
 *
 * The rows are the reference's `res/xml/preferences.xml` — but only the ones this app can honour.
 * The reference also lists Terms of Service, Privacy Policy, Open Source Licenses, Follow
 * KineMaster, More Apps and Device performance information; those lead to a web page or a store
 * listing that this app has no URL for, so they are **not shown**. A row that opens nothing is
 * the defect the audit kept finding, and a Settings screen is where it is most tempting.
 */
@Composable
fun SettingsScreen(
    versionName: String,
    projectCount: Int,
    onResetApp: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingReset by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .background(KineMasterColors.km5_dg6),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // @dimen/toolbar_height is 45dip in the reference.
                .height(45.dp)
                .background(KineMasterColors.km5_dg6)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Back",
                color = KineMasterColors.km5_w100,
                fontSize = 15.sp,
                modifier = Modifier.clickable { onBack() }.testTag("settings.back"),
            )
            Text(
                text = "Settings",
                color = KineMasterColors.km5_w100,
                fontSize = 17.sp,
            )
            Box(Modifier.height(1.dp).fillMaxWidth(0.12f))
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // ── What this app actually knows ────────────────────────────────────────────────
            SettingsGroupHeader("About")
            SettingsRow(
                title = "Version",
                detail = versionName,
                tag = "settings.version",
            )
            SettingsRow(
                title = "Projects",
                detail = projectCount.toString(),
                tag = "settings.projects",
            )

            // ── The one action that is real ─────────────────────────────────────────────────
            SettingsGroupHeader("Data")
            SettingsRow(
                title = "Reset app",
                detail = "Deletes every project, clip and layer",
                tag = "settings.reset",
                isDestructive = true,
                onClick = { confirmingReset = true },
            )
        }
    }

    if (confirmingReset) {
        AlertDialog(
            onDismissRequest = { confirmingReset = false },
            title = { Text("Reset app?") },
            text = {
                Text(
                    "Every project, clip and layer on this device will be deleted. " +
                        "This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingReset = false
                        onResetApp()
                    },
                    modifier = Modifier.testTag("settings.reset.confirm"),
                ) {
                    Text("Delete everything", color = KineMasterColors.km_red)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmingReset = false },
                    modifier = Modifier.testTag("settings.reset.cancel"),
                ) {
                    Text("Cancel", color = KineMasterColors.km5_dg3_w60)
                }
            },
            containerColor = KineMasterColors.km_slate_dark,
        )
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        color = KineMasterColors.km5_dg3_w10_w30,
        fontSize = 12.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsRow(
    title: String,
    detail: String,
    tag: String,
    isDestructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = if (isDestructive) KineMasterColors.km_red else KineMasterColors.km5_w100,
            fontSize = 15.sp,
        )
        Text(
            text = detail,
            color = KineMasterColors.km5_dg3_w10_w30,
            fontSize = 13.sp,
        )
    }
}
