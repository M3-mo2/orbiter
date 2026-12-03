package com.orbiter.feature.editor

import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.orbiter.core.ui.timeline.TimelineTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorGeometryTest {

    @Test
    fun `the portrait tree puts the options panel below the preview`() {
        assertEquals(
            PanelPlacement.BELOW,
            panelPlacement(Configuration.ORIENTATION_PORTRAIT),
        )
    }

    @Test
    fun `the landscape tree puts the options panel to the right of the preview`() {
        assertEquals(
            PanelPlacement.RIGHT,
            panelPlacement(Configuration.ORIENTATION_LANDSCAPE),
        )
    }

    @Test
    fun `the structure tokens match the reference measurements`() {
        assertEquals(46.dp, TimelineTokens.actionBarWidth)
        assertEquals(190.dp, TimelineTokens.optionWidth)
        assertEquals(212.dp, TimelineTokens.optionHeightPortrait)
        assertEquals(36.dp, TimelineTokens.layerRowHeight)
        assertEquals(0xFF1D1C26.toInt(), TimelineTokens.spinnerBg.toArgb())
        assertEquals(0xFF383E49.toInt(), TimelineTokens.actionBarBg.toArgb())
    }
}
