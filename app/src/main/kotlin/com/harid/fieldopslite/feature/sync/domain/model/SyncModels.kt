package com.harid.fieldopslite.feature.sync.domain.model

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import java.time.Instant

/** High-level synchronization lifecycle status exposed to presentation (`FR-008`). */
enum class SyncStatus {
    LOCAL_ONLY,
    SYNCED,
    PENDING,
    SYNCING,
    FAILED,
    CONFLICTED,
}

/** Pure-Kotlin synchronization error domain types (`FR-009`, `FR-013`). */
sealed interface SyncError {
    data object FirebaseNotConfigured : SyncError

    data object Unauthenticated : SyncError

    data object SessionExpired : SyncError

    data object NetworkUnavailable : SyncError

    data object ServiceUnavailable : SyncError

    data object RateLimited : SyncError

    data object PermissionDenied : SyncError

    data object InvalidRemoteData : SyncError

    data object StorageFailure : SyncError

    data object Unknown : SyncError
}

/** Observable summary of synchronization progress, counts, and failures (`FR-008`). */
data class SyncStateSummary(
    val ownerScope: OwnerScope,
    val status: SyncStatus,
    val pendingCount: Int,
    val conflictedCount: Int,
    val lastSuccessfulSyncAt: Instant?,
    val lastError: SyncError?,
    val isSyncInProgress: Boolean,
    val isFirebaseConfigured: Boolean,
)

/**
 * Durable task-level conflict snapshot preserving both complete local and remote task versions
 * (including remote tombstone state and revision metadata) for Feature `009` resolution (`FR-012`).
 */
data class ConflictSnapshot(
    val conflictId: String,
    val ownerScope: OwnerScope.Account,
    val taskId: String,
    val localTask: Task,
    val remoteRecord: RemoteTaskRecord,
    val detectedAt: Instant,
)

/** Outcome of executing a single-flight synchronization pass (`FR-003`–`FR-014`). */
sealed interface SyncRunOutcome {
    data class Succeeded(
        val pushedCount: Int,
        val pulledCount: Int,
        val conflictCount: Int,
    ) : SyncRunOutcome

    data class PartialFailure(
        val pushedCount: Int,
        val pulledCount: Int,
        val conflictCount: Int,
        val error: SyncError,
    ) : SyncRunOutcome

    data object NothingToSync : SyncRunOutcome

    data object StoppedByAccountChange : SyncRunOutcome
}
