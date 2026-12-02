package com.orbiter.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_settings",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class AudioSettingsEntity(
    @PrimaryKey val projectId: String,
    val volume: Int,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val pitchSemitones: Int,
    val eqPreset: String,
    val reverbPreset: String,
)
