package com.harid.fieldopslite.feature.sync.data.local

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import kotlinx.coroutines.flow.Flow
import java.time.Instant

enum class SyncMetadataStatus {
    IDLE,
    SYNCED,
    FAILED,
}

data class SyncMetadataSnapshot(
    val metadata: SyncMetadata,
    val lastSyncStatus: SyncMetadataStatus,
    val lastError: SyncError?,
)

data class PullPageApplyStats(
    val appliedCount: Int,
    val conflictCount: Int,
)

/** Transactional local storage boundary for the synchronization engine. */
interface SyncLocalStore {
    fun observeConflicts(ownerScope: OwnerScope): Flow<List<ConflictSnapshot>>

    fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<ConflictSnapshot?>

    fun observeSyncMetadata(ownerScope: OwnerScope): Flow<SyncMetadataSnapshot?>

    suspend fun getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadataSnapshot?

    suspend fun saveSyncStatus(
        ownerScope: OwnerScope.Account,
        status: SyncMetadataStatus,
        lastError: SyncError?,
        now: Instant,
    )

    suspend fun getActionablePendingChanges(ownerScope: OwnerScope.Account): List<PendingChange>

    suspend fun getTaskIncludingDeleted(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Task?

    suspend fun hasConflict(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Boolean

    suspend fun markOperationInFlight(
        operationId: String,
        updatedAt: Instant,
    )

    suspend fun acknowledgePushSuccess(
        ownerScope: OwnerScope.Account,
        operationId: String,
        taskId: String,
        committedRevision: Long,
    )

    suspend fun recordPushFailure(
        operationId: String,
        updatedAt: Instant,
    )

    suspend fun recordConflictAndClearOutbox(
        ownerScope: OwnerScope.Account,
        conflictId: String,
        operationIdToClear: String?,
        remoteRecord: RemoteTaskRecord,
        detectedAt: Instant,
    )

    suspend fun applyPulledPage(
        ownerScope: OwnerScope.Account,
        records: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats

    suspend fun applyFullSnapshotRecovery(
        ownerScope: OwnerScope.Account,
        remoteRecords: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats

    suspend fun markSyncCompleted(
        ownerScope: OwnerScope.Account,
        lastSuccessfulSyncAt: Instant,
    )

    suspend fun resolveConflictAtomically(
        ownerScope: OwnerScope.Account,
        taskId: String,
        choice: ConflictResolutionChoice,
        newOperationId: String,
        newTaskId: String,
        now: Instant,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError>

    suspend fun clearAccountPartition(ownerScope: OwnerScope.Account)
}
