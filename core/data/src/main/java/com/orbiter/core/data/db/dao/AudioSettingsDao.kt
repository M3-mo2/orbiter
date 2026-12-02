package com.orbiter.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.orbiter.core.data.db.entity.AudioSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioSettingsDao {
    @Query("SELECT * FROM audio_settings WHERE projectId = :projectId")
    fun observe(projectId: String): Flow<AudioSettingsEntity?>

    @Query("SELECT * FROM audio_settings WHERE projectId = :projectId")
    suspend fun get(projectId: String): AudioSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AudioSettingsEntity)

    @Query("DELETE FROM audio_settings WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)
}
