package com.orbiter.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "layers",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clipId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index("clipId")],
)
data class LayerEntity(
    @PrimaryKey val id: String,
    val projectId: String? = null,
    val clipId: String? = null,
    val kind: String,
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotation: Float,
    val zIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String = "",
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val fontSizeSp: Float = 32f,
    val stickerShape: String? = null,
    val contentUri: String? = null,
    val fontFamily: String? = null,
    val motion: String = "NONE",
    val motionDurationMs: Long = 400L,
)
