package com.harid.fieldopslite.feature.sync.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pure-Kotlin test fake for [SyncRepository]. */
open class FakeSyncRepository(
    initialSummary: SyncStateSummary = SyncStateSummary(
        ownerScope = OwnerScope.DeviceLocal,
        status = SyncStatus.LOCAL_ONLY,
        pendingCount = 0,
        conflictedCount = 0,
        lastSuccessfulSyncAt = null,
        lastError = null,
        isSyncInProgress = false,
        isFirebaseConfigured = true,
    ),
) : SyncRepository {
    val summaryFlow = MutableStateFlow(initialSummary)
    val conflictsFlow = MutableStateFlow<AppOutcome<List<ConflictSnapshot>, SyncError>>(
        AppOutcome.Success(emptyList()),
    )

    var nextSyncOutcome: AppOutcome<SyncRunOutcome, SyncError> =
        AppOutcome.Success(SyncRunOutcome.NothingToSync)
    var nextClearPartitionOutcome: AppOutcome<Unit, SyncError> = AppOutcome.Success(Unit)
    var syncCalls = 0
    var scheduleCalls = 0
    val cancelledScopes = mutableListOf<OwnerScope.Account>()
    val clearedPartitions = mutableListOf<OwnerScope.Account>()

    override fun observeSyncSummary(): Flow<SyncStateSummary> = summaryFlow.asStateFlow()

    override fun observeConflicts(ownerScope: OwnerScope): Flow<AppOutcome<List<ConflictSnapshot>, SyncError>> = conflictsFlow.asStateFlow()

    open override suspend fun syncNow(): AppOutcome<SyncRunOutcome, SyncError> {
        syncCalls += 1
        return nextSyncOutcome
    }

    override fun scheduleBackgroundSyncIfNeeded() {
        scheduleCalls += 1
    }

    override suspend fun cancelAccountSync(ownerScope: OwnerScope.Account) {
        cancelledScopes += ownerScope
    }

    override suspend fun clearAccountPartition(ownerScope: OwnerScope.Account): AppOutcome<Unit, SyncError> {
        if (nextClearPartitionOutcome is AppOutcome.Success) {
            clearedPartitions += ownerScope
        }
        return nextClearPartitionOutcome
    }
}
