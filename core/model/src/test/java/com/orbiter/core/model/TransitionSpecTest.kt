package com.orbiter.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitionSpecTest {

    @Test
    fun `a duration longer than half the shorter clip is refused with the reason`() {
        // The shorter clip is 1_000 ms, so its half is 500 ms.
        val result = TransitionSpec.resolveDuration(
            requestedMs = 501L,
            firstClipDurationMs = 4_000L,
            secondClipDurationMs = 1_000L,
        )

        assertTrue(result is TransitionDurationResult.Refused)
        val reason = (result as TransitionDurationResult.Refused).reason
        assertTrue("the refusal names the reason", reason.contains("Unable to apply transition"))
        assertEquals(500L, TransitionSpec.maximumDurationMs(4_000L, 1_000L))
    }

    @Test
    fun `a duration exactly at the ceiling is accepted`() {
        val result = TransitionSpec.resolveDuration(
            requestedMs = 500L,
            firstClipDurationMs = 4_000L,
            secondClipDurationMs = 1_000L,
        )

        assertEquals(TransitionDurationResult.Applied(500L), result)
    }

    @Test
    fun `a zero duration removes the transition`() {
        val spec = TransitionSpec(TransitionType.CROSSFADE, durationMs = 0L)

        assertFalse(spec.isActive)
        val clip = Clip(
            id = "c1",
            projectId = "p1",
            trackIndex = 0,
            startMs = 0L,
            durationMs = 4_000L,
            sourceUri = "file:///tmp/c1.mp4",
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            speed = 1f,
            volumePercent = 100,
            transition = TransitionType.CROSSFADE,
            transitionDurationMs = 0L,
        )
        assertNull(clip.transitionSpec)
    }

    @Test
    fun `a zero-duration request floors the requested value and still removes the mark`() {
        val result = TransitionSpec.resolveDuration(
            requestedMs = -200L,
            firstClipDurationMs = 4_000L,
            secondClipDurationMs = 4_000L,
        )

        assertEquals(TransitionDurationResult.Applied(0L), result)
    }
}
