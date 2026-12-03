package com.orbiter.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 4,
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

        @JvmField
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clips ADD COLUMN effectType TEXT")
                db.execSQL("ALTER TABLE clips ADD COLUMN effectIntensity REAL")
                db.execSQL(
                    "ALTER TABLE clips ADD COLUMN blendMode TEXT NOT NULL DEFAULT 'NORMAL'",
                )
                db.execSQL("ALTER TABLE clips ADD COLUMN opacity REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE clips ADD COLUMN transitionType TEXT")
            }
        }

        @JvmField
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clips ADD COLUMN fadeInMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE clips ADD COLUMN fadeOutMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE clips ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
            }
        }

        @JvmField
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN defaultPhotoDurationMs " +
                        "INTEGER NOT NULL DEFAULT 3000",
                )
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN defaultTransitionMs " +
                        "INTEGER NOT NULL DEFAULT 700",
                )
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN imageFit " +
                        "TEXT NOT NULL DEFAULT 'FIT'",
                )
            }
        }
    }
}
