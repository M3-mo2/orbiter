package com.orbiter.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.orbiter.core.data.db.dao.AudioSettingsDao
import com.orbiter.core.data.db.dao.ClipDao
import com.orbiter.core.data.db.dao.EffectDao
import com.orbiter.core.data.db.dao.LayerDao
import com.orbiter.core.data.db.dao.ProjectDao
import com.orbiter.core.data.db.entity.AudioSettingsEntity
import com.orbiter.core.data.db.entity.ClipEntity
import com.orbiter.core.data.db.entity.EffectEntity
import com.orbiter.core.data.db.entity.LayerEntity
import com.orbiter.core.data.db.entity.ProjectEntity

@Database(
    entities = [
        ProjectEntity::class,
        ClipEntity::class,
        LayerEntity::class,
        AudioSettingsEntity::class,
        EffectEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class OrbiterDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    abstract fun clipDao(): ClipDao

    abstract fun layerDao(): LayerDao

    abstract fun audioSettingsDao(): AudioSettingsDao

    abstract fun effectDao(): EffectDao

    companion object {
        const val NAME = "orbiter.db"
    }
}
