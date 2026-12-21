package com.harid.fieldopslite.feature.task.di

import com.harid.fieldopslite.feature.task.data.remote.FirestoreTaskRemoteDataSource
import com.harid.fieldopslite.feature.task.data.remote.FirestoreTaskRepository
import com.harid.fieldopslite.feature.task.data.remote.TaskRemoteDataSource
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for remote task persistence (`FR-001`–`FR-014`). */
@Module
@InstallIn(SingletonComponent::class)
abstract class TaskRemoteModule {
    @Binds
    @Singleton
    abstract fun bindTaskRemoteDataSource(impl: FirestoreTaskRemoteDataSource): TaskRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindTaskRemoteRepository(impl: FirestoreTaskRepository): TaskRemoteRepository
}
