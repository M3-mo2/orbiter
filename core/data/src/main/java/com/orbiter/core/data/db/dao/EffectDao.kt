package com.orbiter.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.orbiter.core.data.db.entity.EffectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EffectDao {
    @Query("SELECT * FROM effects WHERE clipId = :clipId ORDER BY id ASC")
    fun observeForClip(clipId: String): Flow<List<EffectEntity>>

    @Query("SELECT * FROM effects WHERE clipId = :clipId ORDER BY id ASC")
    suspend fun getForClip(clipId: String): List<EffectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(effect: EffectEntity)

    @Query("DELETE FROM effects WHERE id = :effectId")
    suspend fun deleteById(effectId: String)
}
