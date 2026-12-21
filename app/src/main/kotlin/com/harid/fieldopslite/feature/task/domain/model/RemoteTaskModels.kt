package com.harid.fieldopslite.feature.task.domain.model

import java.time.Instant

/** Owner-scoped remote task snapshot including server change timestamp and idempotency key (`FR-001`, `FR-003`). */
data class RemoteTaskRecord(
    val task: Task,
    val serverUpdatedAt: Instant,
    val lastOperationId: String,
)

/** Opaque string cursor compatible with [SyncMetadata.remoteCursor] (`FR-013`). */
data class RemoteTaskCursor(
    val value: String,
)

/**
 * Paginated incremental remote change-feed response (`FR-002`, `FR-012`, `FR-013`).
 * When [requiresFullResync] is true, an optional retention horizon was exceeded and the caller
 * should reconcile via full-snapshot retrieval before advancing delta sync.
 */
data class RemoteChangePage(
    val records: List<RemoteTaskRecord>,
    val nextCursor: RemoteTaskCursor?,
    val hasMore: Boolean,
    val requiresFullResync: Boolean = false,
)

/** Paginated full-snapshot response for deletion-recovery reconciliation (`FR-012`). */
data class RemoteSnapshotPage(
    val records: List<RemoteTaskRecord>,
    val nextPageToken: String?,
    val hasMore: Boolean,
)

/** Request payload to create a task remotely under an authenticated owner (`FR-001`, `FR-014`). */
data class RemoteCreateTaskRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val draft: TaskDraft,
    val clientCreatedAt: Instant,
    val clientUpdatedAt: Instant,
)

/** Revision-checked request payload to update a remote task (`FR-004`–`FR-007`, `FR-014`). */
data class RemoteUpdateTaskRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val expectedRevision: Long,
    val draft: TaskDraft,
    val clientUpdatedAt: Instant,
)

/** Revision-checked request payload to tombstone-delete a remote task (`FR-005`, `FR-012`, `FR-014`). */
data class RemoteDeleteTaskRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val expectedRevision: Long,
    val deletedAt: Instant,
)

/** Outcome of an atomic revision-checked remote write (`FR-006`, `FR-007`, `FR-014`). */
sealed interface RemoteMutationOutcome {
    data class Committed(val record: RemoteTaskRecord) : RemoteMutationOutcome

    data class Conflict(val remoteRecord: RemoteTaskRecord) : RemoteMutationOutcome
}

/**
 * Pure Kotlin domain error hierarchy for remote task operations (`FR-009`, `FR-011`).
 * Never wraps or exposes Firebase/Firestore exceptions.
 */
sealed interface RemoteTaskError {
    data object FirebaseNotConfigured : RemoteTaskError

    data object Unauthenticated : RemoteTaskError

    data object PermissionDenied : RemoteTaskError

    data class NotFound(val taskId: String) : RemoteTaskError

    data class ValidationFailed(val reason: String) : RemoteTaskError

    data object InvalidCursor : RemoteTaskError

    data object CursorStale : RemoteTaskError

    data class InvalidRemoteData(val taskId: String?) : RemoteTaskError

    data object NetworkUnavailable : RemoteTaskError

    data object Unavailable : RemoteTaskError

    data object RateLimited : RemoteTaskError

    data object Unknown : RemoteTaskError
}
