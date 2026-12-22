package com.harid.fieldopslite.feature.sync.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow

/** Pure-Kotlin synchronization contract coordinating background and foreground sync (`FR-008`, `FR-014`). */
interface SyncRepository {
    fun observeSyncSummary(): Flow<SyncStateSummary>

    fun observeConflicts(ownerScope: OwnerScope): Flow<AppOutcome<List<ConflictSnapshot>, SyncError>>

    suspend fun syncNow(): AppOutcome<SyncRunOutcome, SyncError>

    fun scheduleBackgroundSyncIfNeeded()

    suspend fun cancelAccountSync(ownerScope: OwnerScope.Account)

    suspend fun clearAccountPartition(ownerScope: OwnerScope.Account): AppOutcome<Unit, SyncError>
}
