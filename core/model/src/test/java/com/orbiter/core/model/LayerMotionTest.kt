package com.orbiter.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A motion is a pure function of progress, so its shape can be asserted without a device.
 *
 * These are the numbers the exporter draws, so a regression here is a visible one.
 */
class LayerMotionTest {

    @Test
    fun `no motion is always at rest`() {
        listOf(0f, 0.5f, 1f).forEach { t ->
            assertEquals(LayerFrame.REST, LayerMotion.NONE.frameAt(t))
        }
    }

    @Test
    fun `a fade starts transparent and ends opaque`() {
        assertEquals(0f, LayerMotion.FADE_IN.frameAt(0f).alpha, 0.001f)
        assertEquals(1f, LayerMotion.FADE_IN.frameAt(1f).alpha, 0.001f)
        assertTrue(LayerMotion.FADE_IN.frameAt(0.5f).alpha > 0.4f)
        assertTrue(LayerMotion.FADE_IN.frameAt(0.5f).alpha < 0.6f)
    }

    @Test
    fun `a fade never changes position, only alpha`() {
        LayerMotion.FADE_IN.frameAt(0.3f).let { frame ->
            assertEquals(0f, frame.translateX, 0.0001f)
            assertEquals(0f, frame.translateY, 0.0001f)
            assertEquals(1f, frame.scale, 0.0001f)
        }
    }

    @Test
    fun `a slide ends where the layer belongs`() {
        assertEquals(-1f, LayerMotion.SLIDE_LEFT.frameAt(0f).translateX, 0.001f)
        assertEquals(0f, LayerMotion.SLIDE_LEFT.frameAt(1f).translateX, 0.001f)
        assertEquals(-1f, LayerMotion.SLIDE_UP.frameAt(0f).translateY, 0.001f)
        assertEquals(0f, LayerMotion.SLIDE_UP.frameAt(1f).translateY, 0.001f)
    }

    @Test
    fun `a zoom grows into place`() {
        assertTrue(LayerMotion.ZOOM_IN.frameAt(0f).scale < 0.7f)
        assertEquals(1f, LayerMotion.ZOOM_IN.frameAt(1f).scale, 0.001f)
    }

    @Test
    fun `progress outside the window is clamped, not extrapolated`() {
        // A layer does not slide out the other side because the clock ran past the motion.
        val before = LayerMotion.SLIDE_LEFT.frameAt(-1f)
        val after = LayerMotion.SLIDE_LEFT.frameAt(2f)
        assertEquals(LayerMotion.SLIDE_LEFT.frameAt(0f), before)
        assertEquals(LayerMotion.SLIDE_LEFT.frameAt(1f), after)
    }

    @Test
    fun `every preset produces motion except NONE`() {
        LayerMotion.entries.filter { it != LayerMotion.NONE }.forEach { motion ->
            assertNotEquals(
                "${motion.label} must differ from rest at its midpoint",
                LayerFrame.REST,
                motion.frameAt(0.5f),
            )
        }
    }

    @Test
    fun `an unknown stored name is the rest state, not a crash`() {
        assertEquals(LayerMotion.NONE, LayerMotion.fromName(null))
        assertEquals(LayerMotion.NONE, LayerMotion.fromName("NOT_A_MOTION"))
        assertEquals(LayerMotion.FADE_IN, LayerMotion.fromName("FADE_IN"))
    }
}
