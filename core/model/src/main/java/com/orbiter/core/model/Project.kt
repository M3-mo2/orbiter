package com.orbiter.core.model

data class Project(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val aspectRatio: AspectRatio,
    val clipCount: Int,
)
