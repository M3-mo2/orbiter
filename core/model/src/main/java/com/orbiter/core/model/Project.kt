package com.orbiter.core.model

data class Project(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val aspectRatio: AspectRatio,
    val clipCount: Int,
    val defaultPhotoDurationMs: Long = DEFAULT_PHOTO_DURATION_MS,
    val defaultTransitionMs: Long = DEFAULT_TRANSITION_MS,
    val imageFit: ImageFit = ImageFit.FIT,
) {
    companion object {
        const val DEFAULT_PHOTO_DURATION_MS = 3_000L
        const val DEFAULT_TRANSITION_MS = 700L
    }
}
