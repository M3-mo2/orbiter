package com.orbiter.core.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The editor's active colour is the reference's red.
 *
 * `colors.xml` says `pedit_icon_color_activated = @color/km_red`, and `km_red` is `#ff5b5b`. This
 * app used `#07a499` — which is in the reference's palette, but as `km5_bluegreen`, the accent for
 * a *music layer*. Building a UI from colours that exist in the reference is not the same as
 * building it from the colours the reference uses for that thing, and the difference is visible at
 * a glance: every selected control in this app read as a secondary hue instead of as active.
 */
class AccentColourTest {

    @Test
    fun `the active colour is the reference's red`() {
        assertEquals(KineMasterColors.km_red, OrbiterPalette.Accent)
        assertEquals(0xFFFF5B5B.toInt(), OrbiterPalette.Accent.toArgb())
    }

    @Test
    fun `the active colour is not the music layer accent`() {
        assertNotEquals(
            "km5_bluegreen is the music-layer accent, not the active-control colour",
            KineMasterColors.km5_bluegreen,
            OrbiterPalette.Accent,
        )
    }

    @Test
    fun `secondary text is the reference's pedit_text_color`() {
        assertEquals(KineMasterColors.pedit_text_color, OrbiterPalette.AccentMuted)
    }

    @Test
    fun `the surfaces are the reference's navy and its neighbours`() {
        assertEquals(KineMasterColors.km_navy, OrbiterPalette.Surface)
        assertEquals(KineMasterColors.km_light_cool_gray, OrbiterPalette.OnSurface)
    }
}
