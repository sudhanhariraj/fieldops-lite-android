package com.harid.fieldopslite.feature.task.di

import com.harid.fieldopslite.feature.task.data.datasource.DeviceLocalOwnerScopeProvider
import com.harid.fieldopslite.feature.task.data.datasource.RoomTaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.datasource.TaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskOutboxRepository
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskRepository
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.repository.TaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for the task feature persistence layer. */
@Module
@InstallIn(SingletonComponent::class)
abstract class TaskModule {
    @Binds
    @Singleton
    abstract fun bindTaskLocalDataSource(impl: RoomTaskLocalDataSource): TaskLocalDataSource

    @Binds
    @Singleton
    abstract fun bindTaskRepository(impl: RoomTaskRepository): TaskRepository

    @Binds
    @Singleton
    abstract fun bindTaskOutboxRepository(impl: RoomTaskOutboxRepository): TaskOutboxRepository

    @Binds
    @Singleton
    abstract fun bindOwnerScopeProvider(impl: DeviceLocalOwnerScopeProvider): OwnerScopeProvider
}
