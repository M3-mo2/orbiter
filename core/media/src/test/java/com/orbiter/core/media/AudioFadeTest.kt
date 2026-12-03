package com.orbiter.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFadeTest {

    private val clipStart = 2_000L
    private val duration = 5_000L
    private val fadeIn = 1_000L
    private val fadeOut = 1_000L

    @Test
    fun `fade envelope is zero at the boundaries and one in the middle`() {
        val cases = listOf(
            2_000L to 0f,
            2_500L to 0.5f,
            3_000L to 1f,
            4_500L to 1f,
            6_000L to 1f,
            6_500L to 0.5f,
            7_000L to 0f,
        )
        cases.forEach { (position, expected) ->
            assertEquals(
                "position $position",
                expected,
                fadeMultiplier(position, clipStart, duration, fadeIn, fadeOut),
                0.0001f,
            )
        }
    }

    @Test
    fun `each ramp is monotonic across its window`() {
        var previous = -1f
        for (position in 2_000L..3_000L step 100L) {
            val value = fadeMultiplier(position, clipStart, duration, fadeIn, fadeOut)
            assertTrue("fade in must not fall at $position", value >= previous)
            previous = value
        }

        previous = 2f
        for (position in 6_000L..7_000L step 100L) {
            val value = fadeMultiplier(position, clipStart, duration, fadeIn, fadeOut)
            assertTrue("fade out must not rise at $position", value <= previous)
            previous = value
        }
    }

    @Test
    fun `mute is silent for the whole clip`() {
        listOf(2_000L, 2_500L, 4_500L, 6_500L, 7_000L).forEach { position ->
            assertEquals(
                "muted at $position",
                0f,
                fadeMultiplier(
                    positionMs = position,
                    clipStartMs = clipStart,
                    durationMs = duration,
                    fadeInMs = fadeIn,
                    fadeOutMs = fadeOut,
                    isMuted = true,
                ),
                0f,
            )
        }
    }
}
