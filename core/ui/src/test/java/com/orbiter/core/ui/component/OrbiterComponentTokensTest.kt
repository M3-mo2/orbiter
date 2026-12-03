package com.orbiter.core.ui.component

import androidx.compose.ui.unit.dp
import com.orbiter.core.ui.theme.KineMasterColors
import org.junit.Assert.assertEquals
import org.junit.Test

class OrbiterComponentTokensTest {

    @Test
    fun `button tokens are the measured selectors`() {
        assertEquals(100.dp, OrbiterButtonDefaults.CornerRadius)
        assertEquals(48.dp, OrbiterButtonDefaults.Height)
        assertEquals(24.dp, OrbiterButtonDefaults.HorizontalPadding)
        assertEquals(KineMasterColors.km5_red2, OrbiterButtonDefaults.Primary)
        assertEquals(KineMasterColors.km5_dg1, OrbiterButtonDefaults.Disabled)
    }

    @Test
    fun `field tab snackbar dialog and toolbar tokens are the measured values`() {
        assertEquals(14.dp, OrbiterTextFieldDefaults.CornerRadius)
        assertEquals(KineMasterColors.km_white, OrbiterTextFieldDefaults.FocusStroke)
        assertEquals(KineMasterColors.km5_dg3_w10_w30, OrbiterTextFieldDefaults.Hint)

        assertEquals(2.dp, OrbiterTabRowDefaults.IndicatorHeight)
        assertEquals(KineMasterColors.km5_red2, OrbiterTabRowDefaults.IndicatorColor)
        assertEquals(220, OrbiterTabRowDefaults.IndicatorAnimationMs)

        assertEquals(48.dp, OrbiterSnackbarDefaults.Height)
        assertEquals(KineMasterColors.km5_2b2937, OrbiterSnackbarDefaults.Background)

        assertEquals(0.5f, OrbiterDialogDefaults.ScreenWidthFraction)
        assertEquals(12.dp, OrbiterDialogDefaults.CornerRadius)
        assertEquals(KineMasterColors.km5_dg1, OrbiterDialogDefaults.Divider)

        assertEquals(44.dp, OrbiterToolbarDefaults.Height)
        assertEquals(12.dp, OrbiterToolbarDefaults.TopMargin)
    }
}
