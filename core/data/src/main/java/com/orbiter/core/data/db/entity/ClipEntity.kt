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
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false,
    val effectType: String? = null,
    val effectIntensity: Float? = null,
    val blendMode: String = "NORMAL",
    val opacity: Float = 1f,
    val transitionType: String? = null,
    val transitionDurationMs: Long = 0L,
    val cropLeft: Float = 0f,
    val cropRight: Float = 0f,
    val cropTop: Float = 0f,
    val cropBottom: Float = 0f,
)
