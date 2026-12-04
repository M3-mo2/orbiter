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
    version = 9,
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
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN defaultLayerDurationMs " +
                        "INTEGER NOT NULL DEFAULT 3000",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `layers_new` (" +
                        "`id` TEXT NOT NULL, " +
                        "`projectId` TEXT, " +
                        "`clipId` TEXT, " +
                        "`kind` TEXT NOT NULL, " +
                        "`x` REAL NOT NULL, " +
                        "`y` REAL NOT NULL, " +
                        "`scale` REAL NOT NULL, " +
                        "`rotation` REAL NOT NULL, " +
                        "`zIndex` INTEGER NOT NULL, " +
                        "`startMs` INTEGER NOT NULL, " +
                        "`endMs` INTEGER NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`colorArgb` INTEGER NOT NULL, " +
                        "`fontSizeSp` REAL NOT NULL, " +
                        "`stickerShape` TEXT, " +
                        "`contentUri` TEXT, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`clipId`) REFERENCES `clips`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO `layers_new` (" +
                        "`id`, `projectId`, `clipId`, `kind`, `x`, `y`, `scale`, " +
                        "`rotation`, `zIndex`, `startMs`, `endMs`, `text`, " +
                        "`colorArgb`, `fontSizeSp`, `stickerShape`, `contentUri`) " +
                        "SELECT `id`, " +
                        "(SELECT `projectId` FROM `clips` WHERE `clips`.`id` = `layers`.`clipId`), " +
                        "`clipId`, `kind`, `x`, `y`, `scale`, `rotation`, `zIndex`, " +
                        "`startMs`, `endMs`, '', -1, 32.0, NULL, NULL " +
                        "FROM `layers` " +
                        "WHERE `clipId` IS NULL " +
                        "OR `clipId` IN (SELECT `id` FROM `clips`)",
                )
                db.execSQL("DROP TABLE `layers`")
                db.execSQL("ALTER TABLE `layers_new` RENAME TO `layers`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_layers_projectId` " +
                        "ON `layers` (`projectId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_layers_clipId` " +
                        "ON `layers` (`clipId`)",
                )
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

        @JvmField
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // NONE is the rest state, which is what every existing layer already draws as.
                db.execSQL("ALTER TABLE layers ADD COLUMN motion TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL(
                    "ALTER TABLE layers ADD COLUMN motionDurationMs " +
                        "INTEGER NOT NULL DEFAULT 400",
                )
            }
        }

        @JvmField
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Zero on every edge means uncropped, which is what every existing clip is.
                listOf("cropLeft", "cropRight", "cropTop", "cropBottom").forEach { column ->
                    db.execSQL(
                        "ALTER TABLE clips ADD COLUMN $column REAL NOT NULL DEFAULT 0.0",
                    )
                }
            }
        }

        @JvmField
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Null means "the platform default face", which is what every existing text
                // layer already draws with, so the column needs no backfill.
                db.execSQL("ALTER TABLE layers ADD COLUMN fontFamily TEXT")
            }
        }

        @JvmField
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE clips ADD COLUMN transitionDurationMs " +
                        "INTEGER NOT NULL DEFAULT 0",
                )
            }
        }
    }
}
