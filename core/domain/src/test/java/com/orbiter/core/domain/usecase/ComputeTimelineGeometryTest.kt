package com.orbiter.core.domain.usecase

import com.orbiter.core.model.Clip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputeTimelineGeometryTest {
    private val geometry = ComputeTimelineGeometry()

    @Test
    fun `empty timeline has no geometry`() {
        val result = geometry(emptyList())

        assertEquals(0L, result.totalDurationMs)
        assertTrue(result.clips.isEmpty())
    }

    @Test
    fun `single clip fills the timeline`() {
        val clip = clip(id = "a", startMs = 0L, durationMs = 10_000L)

        val result = geometry(listOf(clip))

        assertEquals(10_000L, result.totalDurationMs)
        assertEquals(1, result.clips.size)
        assertEquals("a", result.clips.single().clipId)
        assertEquals(0f, result.clips.single().x, 0.0001f)
        assertEquals(1f, result.clips.single().width, 0.0001f)
    }

    @Test
    fun `overlapping clips keep their offsets`() {
        val first = clip(id = "a", startMs = 0L, durationMs = 4_000L)
        val second = clip(id = "b", startMs = 2_000L, durationMs = 4_000L)

        val result = geometry(listOf(first, second))

        assertEquals(6_000L, result.totalDurationMs)
        assertEquals(0f, result.clips[0].x, 0.0001f)
        assertEquals(4f / 6f, result.clips[0].width, 0.0001f)
        assertEquals(2f / 6f, result.clips[1].x, 0.0001f)
        assertEquals(4f / 6f, result.clips[1].width, 0.0001f)
    }

    @Test
    fun `speed shortens the rendered duration`() {
        val fast = clip(
            id = "fast",
            startMs = 0L,
            durationMs = 8_000L,
            speed = 2f,
        )
        val normal = clip(
            id = "normal",
            startMs = 1_000L,
            durationMs = 3_000L,
        )

        val result = geometry(listOf(fast, normal))

        assertEquals(4_000L, result.totalDurationMs)
        assertEquals(4_000L, result.clips[0].durationMs)
        assertEquals(1f, result.clips[0].width, 0.0001f)
        assertEquals(0.25f, result.clips[1].x, 0.0001f)
        assertEquals(0.75f, result.clips[1].width, 0.0001f)
    }

    @Test
    fun `trimmed source drives the rendered duration`() {
        val trimmed = clip(
            id = "trimmed",
            startMs = 0L,
            durationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 7_000L,
        )

        val result = geometry(listOf(trimmed))

        assertEquals(5_000L, result.totalDurationMs)
        assertEquals(1f, result.clips.single().width, 0.0001f)
    }

    private fun clip(
        id: String,
        startMs: Long,
        durationMs: Long,
        speed: Float = 1f,
        trimStartMs: Long = 0L,
        trimEndMs: Long = durationMs,
    ) = Clip(
        id = id,
        projectId = "project",
        trackIndex = 0,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "content://clip/$id",
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        speed = speed,
        volumePercent = 100,
    )
}
