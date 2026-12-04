package com.orbiter.core.ui.theme

import androidx.compose.ui.graphics.Color

object OrbiterPalette {
    val Background = Color(0xFF0A0E0F)
    val Surface = Color(0xFF14171C)
    val Elevated = Color(0xFF20292C)
    val Selected = Color(0xFF394550)
    val Unselected = Color(0xFF2B343D)
    /**
     * `pedit_icon_color_activated` is `@color/km_red` in the reference's own colours — the
     * editor marks the active tool, the selected clip and the playhead in red, not in a
     * secondary hue. This was `#07A499` (the reference's `km5_bluegreen`, a *music layer*
     * accent), so every selected control in this app read as the wrong kind of selection.
     */
    val Accent = Color(0xFFFF5B5B)

    /** `pedit_text_color` — the reference's secondary text, for de-emphasised labels. */
    val AccentMuted = Color(0xFFAFB0B3)
    val OnBackground = Color(0xFFE4E5E7)
    val OnSurface = Color(0xFFE4E5E7)
    val Muted = Color(0xFF8F9094)
    val Card = Color(0xFF191C23)
    val OnAccent = Color(0xFF03211F)
    val Error = Color(0xFFF95050)
}
