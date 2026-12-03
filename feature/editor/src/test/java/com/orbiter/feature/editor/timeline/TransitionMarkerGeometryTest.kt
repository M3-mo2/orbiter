package com.orbiter.feature.editor.timeline

import org.junit.Assert.assertEquals
import org.junit.Test

class TransitionMarkerGeometryTest {

    @Test
    fun `the timeline marker range grows with the transition duration`() {
        val short = transitionRange(
            firstLeft = 0f,
            firstWidth = 400f,
            secondLeft = 400f,
            secondWidth = 400f,
            durationMs = 500L,
            ppsPx = 40f,
        )
        val long = transitionRange(
            firstLeft = 0f,
            firstWidth = 400f,
            secondLeft = 400f,
            secondWidth = 400f,
            durationMs = 1_000L,
            ppsPx = 40f,
        )

        assertEquals(20f, short[1] - short[0], 0.001f)
        assertEquals(40f, long[1] - long[0], 0.001f)
        assertEquals(400f, (short[0] + short[1]) / 2f, 0.001f)
        assertEquals(400f, (long[0] + long[1]) / 2f, 0.001f)
    }

    @Test
    fun `a zero duration yields an empty marker range`() {
        val range = transitionRange(
            firstLeft = 0f,
            firstWidth = 400f,
            secondLeft = 400f,
            secondWidth = 400f,
            durationMs = 0L,
            ppsPx = 40f,
        )

        assertEquals(range[0], range[1], 0f)
    }
}
