package com.orbiter.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.orbiter.core.data.db.entity.LayerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LayerDao {
    @Query(
        "SELECT layers.* FROM layers " +
            "INNER JOIN clips ON layers.clipId = clips.id " +
            "WHERE clips.projectId = :projectId " +
            "ORDER BY layers.zIndex ASC, layers.startMs ASC",
    )
    fun observeLayersForProject(projectId: String): Flow<List<LayerEntity>>

    @Query(
        "SELECT layers.* FROM layers " +
            "INNER JOIN clips ON layers.clipId = clips.id " +
            "WHERE clips.projectId = :projectId " +
            "ORDER BY layers.zIndex ASC, layers.startMs ASC",
    )
    suspend fun getLayersForProject(projectId: String): List<LayerEntity>

    @Query("SELECT * FROM layers WHERE clipId = :clipId ORDER BY zIndex ASC, startMs ASC")
    suspend fun getLayersForClip(clipId: String): List<LayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(layer: LayerEntity)

    @Update
    suspend fun update(layer: LayerEntity)

    @Query("DELETE FROM layers WHERE id = :layerId")
    suspend fun deleteById(layerId: String)
}
