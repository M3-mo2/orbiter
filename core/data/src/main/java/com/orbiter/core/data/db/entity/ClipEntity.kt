package com.orbiter.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clips",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("projectId"),
        Index("trackIndex"),
    ],
)
data class ClipEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val trackIndex: Int,
    val startMs: Long,
    val durationMs: Long,
    val sourceUri: String,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float,
    val volumePercent: Int,
)
