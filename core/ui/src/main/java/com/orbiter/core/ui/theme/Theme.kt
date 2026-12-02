package com.orbiter.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OrbiterColorScheme = darkColorScheme(
    primary = OrbiterPalette.Accent,
    onPrimary = OrbiterPalette.OnAccent,
    primaryContainer = OrbiterPalette.Elevated,
    onPrimaryContainer = OrbiterPalette.OnBackground,
    secondary = OrbiterPalette.Selected,
    onSecondary = OrbiterPalette.OnBackground,
    secondaryContainer = OrbiterPalette.Unselected,
    onSecondaryContainer = OrbiterPalette.OnBackground,
    background = OrbiterPalette.Background,
    onBackground = OrbiterPalette.OnBackground,
    surface = OrbiterPalette.Surface,
    onSurface = OrbiterPalette.OnSurface,
    surfaceVariant = OrbiterPalette.Elevated,
    onSurfaceVariant = OrbiterPalette.AccentMuted,
    error = OrbiterPalette.Error,
    onError = OrbiterPalette.OnAccent,
    outline = OrbiterPalette.Selected,
)

@Composable
fun OrbiterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrbiterColorScheme,
        content = content,
    )
}
