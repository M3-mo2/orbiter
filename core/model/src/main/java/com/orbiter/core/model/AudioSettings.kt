package com.orbiter.core.model

data class AudioSettings(
    val volume: Int = 100,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val pitchSemitones: Int = 0,
    val eqPreset: String = "Natural",
    val reverbPreset: String = "None",
)
