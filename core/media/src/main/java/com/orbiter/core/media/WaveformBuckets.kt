package com.orbiter.core.media

import kotlin.math.abs

/** Reduces interleaved 16-bit PCM to per-bucket maximum absolute peaks in 0..1. */
internal fun bucketPeaks(samples: ShortArray, buckets: Int): List<Float> {
    if (samples.isEmpty() || buckets <= 0) return emptyList()
    val peaks = ArrayList<Float>(buckets)
    for (bucket in 0 until buckets) {
        val start = (bucket.toLong() * samples.size / buckets).toInt()
        val end = ((bucket + 1).toLong() * samples.size / buckets)
            .toInt()
            .coerceAtMost(samples.size)
        var peak = 0
        var index = start
        while (index < end) {
            val value = abs(samples[index].toInt())
            if (value > peak) peak = value
            index++
        }
        peaks.add((peak / 32768f).coerceIn(0f, 1f))
    }
    return peaks
}

