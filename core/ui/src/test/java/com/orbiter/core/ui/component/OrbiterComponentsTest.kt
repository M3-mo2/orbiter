package com.orbiter.core.ui.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.core.ui.theme.OrbiterTheme
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w400dp-h800dp-xhdpi")
class OrbiterComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the primary button is the reference's gradient, not a flat red`() {
        // rect_gradient_red_round_enabled.xml runs #F8C17E -> #FF5B5B across the width. A flat
        // fill was what this app shipped, and it reads as a duller button at every size.
        val primary = renderButton(OrbiterButtonVariant.Primary)
        val left = primary.getPixel(4, FILL_Y)
        val right = primary.getPixel(primary.width - 202, FILL_Y)
        assertNotEquals(
            "the primary fill is flat again: nothing changes across the button",
            left,
            right,
        )
    }

    @Test
    fun `the secondary and light variants paint the measured fills`() {
        assertEquals(
            OrbiterButtonDefaults.Secondary.toArgb(),
            renderButton(OrbiterButtonVariant.Secondary).getPixel(FILL_X, FILL_Y),
        )
        assertEquals(
            KineMasterColors.km_white.toArgb(),
            renderButton(OrbiterButtonVariant.Light).getPixel(FILL_X, FILL_Y),
        )
    }

    @Test
    fun `a disabled button paints the shared disabled fill`() {
        assertEquals(
            KineMasterColors.km5_dg1.toArgb(),
            renderButton(OrbiterButtonVariant.Primary, enabled = false).getPixel(FILL_X, FILL_Y),
        )
    }

    @Test
    fun `the button is a hundred dp pill`() {
        assertEquals(100.dp, OrbiterButtonDefaults.CornerRadius)

        val bitmap = renderButton(OrbiterButtonVariant.Primary)
        assertEquals("the pill corner is outside the button", Color.Black.toArgb(), bitmap.getPixel(20, 2))
        assertNotEquals(
            "the middle of the button must be painted",
            Color.Black.toArgb(),
            bitmap.getPixel(100, 2),
        )
    }

    @Test
    fun `the dialog is half of the screen width`() {
        composeRule.setContent {
            OrbiterTheme {
                OrbiterDialog(
                    title = "Rename project",
                    onDismissRequest = {},
                    modifier = Modifier.testTag("dialog"),
                    body = "A body",
                    buttons = {
                        OrbiterButton(text = "Cancel", onClick = {})
                    },
                )
            }
        }
        composeRule.waitForIdle()

        val widthPx = composeRule.onNodeWithTag("dialog").fetchSemanticsNode().size.width
        val expectedPx = with(composeRule.density) {
            (400.dp * OrbiterDialogDefaults.ScreenWidthFraction).toPx()
        }
        assertEquals(expectedPx.roundToInt(), widthPx)
    }

    @Test
    fun `the snackbar has zero horizontal margin and is 48 dp tall`() {
        composeRule.setContent {
            OrbiterTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    OrbiterSnackbar(
                        message = "Project renamed",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag("snackbar"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val root = composeRule.onRoot().fetchSemanticsNode()
        val bar = composeRule.onNodeWithTag("snackbar").fetchSemanticsNode()
        assertEquals(root.size.width, bar.size.width)
        assertEquals(0f, bar.boundsInRoot.left, 0.5f)
        assertEquals(root.boundsInRoot.right, bar.boundsInRoot.right, 0.5f)
        assertEquals(
            with(composeRule.density) { 48.dp.toPx() }.roundToInt(),
            bar.size.height,
        )
    }

    private fun renderButton(
        variant: OrbiterButtonVariant,
        enabled: Boolean = true,
    ): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                OrbiterTheme {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        OrbiterButton(
                            text = "Action",
                            onClick = {},
                            variant = variant,
                            enabled = enabled,
                            modifier = Modifier
                                .width(240.dp)
                                .height(48.dp)
                                .testTag("button"),
                        )
                    }
                }
            }
        }
        activity.setContentView(view)
        repeat(3) {
            ShadowLooper.idleMainLooper()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(BUTTON_VIEW_WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(BUTTON_VIEW_HEIGHT, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, BUTTON_VIEW_WIDTH, BUTTON_VIEW_HEIGHT)
        }

        val bitmap = Bitmap.createBitmap(
            BUTTON_VIEW_WIDTH,
            BUTTON_VIEW_HEIGHT,
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private companion object {
        const val BUTTON_VIEW_WIDTH = 480
        const val BUTTON_VIEW_HEIGHT = 96
        const val FILL_X = 20
        const val FILL_Y = 48
    }
}
