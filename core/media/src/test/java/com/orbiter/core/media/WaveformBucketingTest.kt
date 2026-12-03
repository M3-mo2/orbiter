package com.orbiter.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformBucketingTest {

    @Test
    fun `known peaks land in their buckets`() {
        val samples = shortArrayOf(
            1_000,
            -2_000,
            3_000,
            -4_000,
            5_000,
            -6_000,
            7_000,
            -8_000,
        )

        val peaks = bucketPeaks(samples, buckets = 4)

        assertEquals(4, peaks.size)
        assertEquals(2_000f / 32_768f, peaks[0], 0.0001f)
        assertEquals(4_000f / 32_768f, peaks[1], 0.0001f)
        assertEquals(6_000f / 32_768f, peaks[2], 0.0001f)
        assertEquals(8_000f / 32_768f, peaks[3], 0.0001f)
    }

    @Test
    fun `the loudest sample wins inside a bucket and full scale is one`() {
        val samples = shortArrayOf(100, -200, 300, -32_768, 10, 20)

        val peaks = bucketPeaks(samples, buckets = 2)

        assertEquals(300f / 32_768f, peaks[0], 0.0001f)
        assertEquals(1f, peaks[1], 0.0001f)
    }

    @Test
    fun `no samples or no buckets yields nothing`() {
        assertTrue(bucketPeaks(ShortArray(0), buckets = 8).isEmpty())
        assertTrue(bucketPeaks(shortArrayOf(1, 2, 3), buckets = 0).isEmpty())
    }
}
