package com.orbiter.core.data.di

import android.content.Context
import androidx.room.Room
import com.orbiter.core.data.db.OrbiterDatabase
import com.orbiter.core.data.db.dao.AudioSettingsDao
import com.orbiter.core.data.db.dao.ClipDao
import com.orbiter.core.data.db.dao.EffectDao
import com.orbiter.core.data.db.dao.LayerDao
import com.orbiter.core.data.db.dao.ProjectDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): OrbiterDatabase =
        Room.databaseBuilder(context, OrbiterDatabase::class.java, OrbiterDatabase.NAME)
            .addMigrations(
                OrbiterDatabase.MIGRATION_1_2,
                OrbiterDatabase.MIGRATION_2_3,
                OrbiterDatabase.MIGRATION_3_4,
                OrbiterDatabase.MIGRATION_4_5,
                OrbiterDatabase.MIGRATION_5_6,
                OrbiterDatabase.MIGRATION_6_7,
                OrbiterDatabase.MIGRATION_7_8,
                OrbiterDatabase.MIGRATION_8_9,
            )
            .build()

    @Provides
    fun provideProjectDao(database: OrbiterDatabase): ProjectDao = database.projectDao()

    @Provides
    fun provideClipDao(database: OrbiterDatabase): ClipDao = database.clipDao()

    @Provides
    fun provideLayerDao(database: OrbiterDatabase): LayerDao = database.layerDao()

    @Provides
    fun provideAudioSettingsDao(database: OrbiterDatabase): AudioSettingsDao =
        database.audioSettingsDao()

    @Provides
    fun provideEffectDao(database: OrbiterDatabase): EffectDao = database.effectDao()
}
