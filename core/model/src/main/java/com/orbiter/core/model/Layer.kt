package com.orbiter.core.model

enum class LayerKind {
    TEXT,
    STICKER,
    HANDWRITING,
    IMAGE,
}

data class LayerTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
)

data class Layer(
    val id: String,
    val clipId: String,
    val kind: LayerKind,
    val transform: LayerTransform,
    val zIndex: Int,
    val startMs: Long,
    val endMs: Long,
)
