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
    val defaultLayerDurationMs: Long = DEFAULT_LAYER_DURATION_MS,
) {
    companion object {
        const val DEFAULT_PHOTO_DURATION_MS = 3_000L
        const val DEFAULT_TRANSITION_MS = 700L

        /** layer_def_duration — Default Duration of a Layer, three seconds. */
        const val DEFAULT_LAYER_DURATION_MS = 3_000L
    }
}
