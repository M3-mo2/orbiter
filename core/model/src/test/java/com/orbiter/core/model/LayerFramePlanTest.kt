package com.orbiter.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The flipbook plan: how many stills a motion costs and how they divide the layer's time.
 *
 * The point of asserting the count is that it is time the exporter spends rendering PNGs. A plan
 * that asked for one frame per millisecond would work and take minutes.
 */
class LayerFramePlanTest {

    private fun layer(
        durationMs: Long = 3_000L,
        motion: LayerMotion = LayerMotion.FADE_IN,
        motionDurationMs: Long = 400L,
    ) = Layer(
        id = "l1",
        kind = LayerKind.TEXT,
        transform = LayerTransform(),
        zIndex = 0,
        startMs = 0L,
        endMs = durationMs,
        motion = motion,
        motionDurationMs = motionDurationMs,
    )

    @Test
    fun `no motion needs no frames`() {
        assertTrue(LayerFramePlan.motionFrames(layer(motion = LayerMotion.NONE), LayerMotion.NONE).isEmpty())
    }

    @Test
    fun `a 400ms motion at five frames a second is two stills`() {
        assertEquals(2, LayerFramePlan.motionFrames(layer(), LayerMotion.FADE_IN).size)
    }

    @Test
    fun `the frames cover exactly the motion, no more`() {
        val plan = LayerFramePlan.motionFrames(layer(), LayerMotion.FADE_IN)
        assertEquals(400L, plan.sumOf { it.durationMs })
        assertEquals(0L, plan.first().startMs)
    }

    @Test
    fun `progress runs from zero to one across the plan`() {
        val plan = LayerFramePlan.motionFrames(layer(), LayerMotion.FADE_IN)
        assertEquals(0f, plan.first().progress, 0.001f)
        assertEquals(1f, plan.last().progress, 0.001f)
    }

    @Test
    fun `a short layer cannot have a longer motion than itself`() {
        val plan = LayerFramePlan.motionFrames(
            layer(durationMs = 200L),
            LayerMotion.FADE_IN,
            motionDurationMs = 5_000L,
        )
        assertTrue(
            "a 200ms layer must not plan a 5s motion: ${plan.sumOf { it.durationMs }}ms",
            plan.sumOf { it.durationMs } <= 200L,
        )
        assertTrue(plan.isNotEmpty())
    }

    @Test
    fun `a layer shorter than one frame still gets one`() {
        val plan = LayerFramePlan.motionFrames(
            layer(durationMs = 50L),
            LayerMotion.FADE_IN,
            motionDurationMs = 400L,
        )
        assertEquals("a motion on a 50ms layer is one still, not zero", 1, plan.size)
    }
}
