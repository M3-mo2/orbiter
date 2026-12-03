package com.orbiter.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val aspectRatio: String,
    val clipCount: Int,
    val defaultPhotoDurationMs: Long,
    val defaultTransitionMs: Long,
    val imageFit: String,
    val defaultLayerDurationMs: Long,
)
