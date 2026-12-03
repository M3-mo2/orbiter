@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.OrbiterPalette
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ExportSheet(
    state: ExportSheetState,
    onBitrate: (ExportBitrate) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val storagePermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onStart()
    }
    val startWithStoragePermission = {
        if (needsLegacyStoragePermission(context)) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            onStart()
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .testTag("editor.export.scrim"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .testTag("editor.export.sheet"),
            shape = RoundedCornerShape(14.dp),
            color = OrbiterPalette.Elevated,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                when (state) {
                    is ExportSheetState.Configure -> {
                        Text(
                            text = stringResource(R.string.export_dialog_title),
                            color = OrbiterPalette.OnSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (state.isEmpty) {
                            Text(
                                text = stringResource(R.string.export_empty_message),
                                color = OrbiterPalette.Muted,
                                fontSize = 13.sp,
                            )
                        } else {
                            BitratePicker(
                                selected = state.bitrate,
                                onBitrate = onBitrate,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.export_size_estimate),
                                    color = OrbiterPalette.Muted,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        stringResource(R.string.export_actual_size),
                                        state.estimatedSizeMb,
                                    ),
                                    color = OrbiterPalette.OnSurface,
                                    fontSize = 13.sp,
                                    modifier = Modifier.testTag("editor.export.size"),
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = stringResource(R.string.export_cancel),
                                    color = OrbiterPalette.AccentMuted,
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            Button(
                                onClick = startWithStoragePermission,
                                enabled = !state.isEmpty,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbiterPalette.Accent,
                                    contentColor = OrbiterPalette.OnAccent,
                                ),
                                modifier = Modifier.testTag("editor.export.start"),
                            ) {
                                Text(text = stringResource(R.string.export_export))
                            }
                        }
                    }

                    is ExportSheetState.Running -> {
                        Text(
                            text = stringResource(R.string.export_dialog_message),
                            color = OrbiterPalette.OnSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { state.fraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = OrbiterPalette.Accent,
                            trackColor = OrbiterPalette.Unselected,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                stringResource(R.string.export_progress),
                                (state.fraction.coerceIn(0f, 1f) * 100f).roundToInt(),
                            ),
                            color = OrbiterPalette.AccentMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.testTag("editor.export.percent"),
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Button(
                                onClick = onCancel,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbiterPalette.Error,
                                    contentColor = OrbiterPalette.OnSurface,
                                ),
                                modifier = Modifier.testTag("editor.export.cancel"),
                            ) {
                                Text(text = stringResource(R.string.export_cancel))
                            }
                        }
                    }

                    is ExportSheetState.Succeeded -> {
                        Text(
                            text = stringResource(R.string.export_completed),
                            color = OrbiterPalette.OnSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        SelectionContainer {
                            Text(
                                text = state.uri,
                                color = OrbiterPalette.AccentMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.testTag("editor.export.uri"),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = stringResource(R.string.export_close),
                                    color = OrbiterPalette.AccentMuted,
                                )
                            }
                            Button(
                                onClick = { openExport(context, state.uri) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbiterPalette.Accent,
                                    contentColor = OrbiterPalette.OnAccent,
                                ),
                            ) {
                                Text(text = stringResource(R.string.export_open))
                            }
                        }
                    }

                    is ExportSheetState.Failed -> {
                        Text(
                            text = stringResource(R.string.export_error_msg),
                            color = OrbiterPalette.OnSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(10.dp))
                        SelectionContainer {
                            Text(
                                text = state.reason,
                                color = OrbiterPalette.Error,
                                fontSize = 13.sp,
                                modifier = Modifier.testTag("editor.export.reason"),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = stringResource(R.string.export_close),
                                    color = OrbiterPalette.AccentMuted,
                                )
                            }
                            Button(
                                onClick = { copyToClipboard(context, state.reason) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrbiterPalette.Accent,
                                    contentColor = OrbiterPalette.OnAccent,
                                ),
                            ) {
                                Text(text = stringResource(R.string.export_copy))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.export_dialog_warning),
                    color = OrbiterPalette.Muted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun BitratePicker(
    selected: ExportBitrate,
    onBitrate: (ExportBitrate) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.export_bitrate_menu),
            color = OrbiterPalette.Muted,
            fontSize = 13.sp,
        )
        Row {
            BitrateChip(
                label = stringResource(R.string.export_bitrate_high),
                selected = selected == ExportBitrate.HIGH,
                onClick = { onBitrate(ExportBitrate.HIGH) },
            )
            Spacer(Modifier.width(2.dp))
            BitrateChip(
                label = stringResource(R.string.export_bitrate_low),
                selected = selected == ExportBitrate.LOW,
                onClick = { onBitrate(ExportBitrate.LOW) },
            )
        }
    }
}

@Composable
private fun BitrateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.testTag("editor.export.bitrate"),
    ) {
        Text(
            text = label,
            color = if (selected) OrbiterPalette.Accent else OrbiterPalette.AccentMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun needsLegacyStoragePermission(context: Context): Boolean =
    Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.P &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
        PackageManager.PERMISSION_GRANTED

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("ORBITER export", text))
}

private fun openExport(context: Context, uri: String) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nothing can play the export; the uri stays selectable in the sheet.
    }
}
