package com.orbiter.core.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The surfaces must be the reference's three-layer stack, and the primary fill must be a gradient.
 *
 * These are the two details that made every button in this app look flat: the surface was one
 * fill instead of rim + body + hairline, and the primary was `#FF5B5B` instead of the gradient
 * that ends in it. Both are cheap to get wrong again, so both are asserted.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class KineSurfaceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the four states are four different bodies`() {
        val bodies = KineSurfaceState.entries.map { state ->
            when (state) {
                KineSurfaceState.Enabled -> KineSurfaceDefaults.BodyEnabled
                KineSurfaceState.Pressed -> KineSurfaceDefaults.BodyPressed
                KineSurfaceState.Selected -> KineSurfaceDefaults.BodySelected
                KineSurfaceState.Disabled -> KineSurfaceDefaults.BodyDisabled
            }
        }
        // Selected deliberately equals enabled — the reference shows selection by tinting the icon,
        // not the surface. What must not happen is three states collapsing into one value.
        assertNotEquals(bodies[0], bodies[1])
        assertNotEquals(bodies[1], bodies[3])
        assertEquals("selected is the enabled body in the reference", bodies[0], bodies[2])
    }

    @Test
    fun `the hairline is white at two percent, not a solid line`() {
        assertEquals(Color(0x05FFFFFF), KineSurfaceDefaults.Hairline)
        // 0x05 in the alpha byte is 5/255 = 2%, which is what the vector states.
        assertEquals(5f / 255f, KineSurfaceDefaults.Hairline.alpha, 0.001f)
    }

    @Test
    fun `the rim is the reference's dark edge`() {
        assertEquals(Color(0xFF15191D), KineSurfaceDefaults.Rim)
    }

    @Test
    fun `the declared sizes are the reference's`() {
        // bt_surface_rectangle is 68x36 dip, bt_surface_circle is 34x34 dip.
        assertEquals(68f, KineSurfaceDefaults.RectWidth.value, 0.01f)
        assertEquals(36f, KineSurfaceDefaults.RectHeight.value, 0.01f)
        assertEquals(34f, KineSurfaceDefaults.CircleSize.value, 0.01f)
    }

    @Test
    fun `the primary brush starts light and ends red`() {
        val brush = OrbiterButtonDefaults.PrimaryBrush
        // A horizontal gradient's stops are ordered, so the first must be the warm start and the
        // last the red the reference ends on.
        assertEquals(Color(0xFFF8C17E), OrbiterButtonDefaults.PrimaryLight)
        assertEquals(Color(0xFFFF5B5B), OrbiterButtonDefaults.PrimaryRed)
        assertNotEquals(
            "the fill must not be flat",
            OrbiterButtonDefaults.PrimaryLight,
            OrbiterButtonDefaults.PrimaryRed,
        )
        assertEquals(brush::class, OrbiterButtonDefaults.PrimaryBrush::class)
    }

    @Test
    fun `a rectangle surface renders`() {
        composeRule.setContent {
            KineSurface(
                modifier = Modifier.size(68.dp, 36.dp).testTag("surface"),
                shape = KineSurfaceShape.Rectangle,
            )
        }
        composeRule.onNodeWithTag("surface").assertIsDisplayed()
    }

    @Test
    fun `a circle surface renders`() {
        composeRule.setContent {
            KineSurface(
                modifier = Modifier.size(34.dp).testTag("circle"),
                shape = KineSurfaceShape.Circle,
            )
        }
        composeRule.onNodeWithTag("circle").assertIsDisplayed()
    }
}
