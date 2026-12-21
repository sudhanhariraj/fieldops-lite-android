package com.harid.fieldopslite.feature.sync.di

import com.harid.fieldopslite.feature.sync.data.engine.SyncRunner
import com.harid.fieldopslite.feature.sync.data.engine.TaskSyncEngine
import com.harid.fieldopslite.feature.sync.data.local.RoomSyncLocalStore
import com.harid.fieldopslite.feature.sync.data.local.SyncLocalStore
import com.harid.fieldopslite.feature.sync.data.repository.OfflineConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.data.repository.OfflineSyncRepository
import com.harid.fieldopslite.feature.sync.data.scheduler.WorkManagerSyncScheduler
import com.harid.fieldopslite.feature.sync.domain.repository.ConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.repository.SyncScheduleTrigger
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for offline synchronization engine, WorkManager scheduling, and local sync store. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds
    @Singleton
    abstract fun bindSyncLocalStore(impl: RoomSyncLocalStore): SyncLocalStore

    @Binds
    @Singleton
    abstract fun bindSyncRunner(impl: TaskSyncEngine): SyncRunner

    @Binds
    @Singleton
    abstract fun bindSyncScheduleTrigger(impl: WorkManagerSyncScheduler): SyncScheduleTrigger

    @Binds
    @Singleton
    abstract fun bindSyncRepository(impl: OfflineSyncRepository): SyncRepository

    @Binds
    @Singleton
    abstract fun bindConflictResolutionRepository(
        impl: OfflineConflictResolutionRepository,
    ): ConflictResolutionRepository
}
