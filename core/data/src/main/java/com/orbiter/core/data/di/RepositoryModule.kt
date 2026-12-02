package com.orbiter.core.data.di

import com.orbiter.core.data.repository.ProjectRepositoryImpl
import com.orbiter.core.domain.repository.ProjectRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindProjectRepository(implementation: ProjectRepositoryImpl): ProjectRepository
}
