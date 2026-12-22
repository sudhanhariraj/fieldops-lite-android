package com.harid.fieldopslite.feature.task.data.remote

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.codec.DecodedRemoteCursor
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteCreateRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteDeleteRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteUpdateRequest
import java.time.Instant

/**
 * Contract test double mirroring Firestore transaction, revision, tombstone, composite-cursor,
 * and owner-isolation guarantees (`FR-001`–`FR-014`).
 */
class InMemoryTaskRemoteDataSource(
    override var isConfigured: Boolean = true,
    var authenticatedUserId: String? = null,
    private val timeProvider: FakeTimeProvider = FakeTimeProvider(Instant.parse("2026-12-21T10:00:00Z")),
    private val cursorCodec: RemoteCursorCodec = RemoteCursorCodec(),
) : TaskRemoteDataSource {
    private val recordsByOwner = linkedMapOf<String, LinkedHashMap<String, RemoteTaskRecord>>()
    var nextForcedError: RemoteTaskError? = null

    fun seedRecord(record: RemoteTaskRecord) {
        val ownerId = (record.task.ownerScope as OwnerScope.Account).accountId
        recordsByOwner.getOrPut(ownerId) { linkedMapOf() }[record.task.id] = record
    }

    fun rawCount(ownerId: String): Int = recordsByOwner[ownerId]?.size ?: 0

    override suspend fun createTask(
        request: ValidatedRemoteCreateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        guardAccess(request.ownerId)?.let { return AppOutcome.Failure(it) }
        val ownerTasks = recordsByOwner.getOrPut(request.ownerId) { linkedMapOf() }
        val existing = ownerTasks[request.taskId]
        if (existing != null) {
            return if (existing.lastOperationId == request.operationId) {
                AppOutcome.Success(RemoteMutationOutcome.Committed(existing))
            } else {
                AppOutcome.Success(RemoteMutationOutcome.Conflict(existing))
            }
        }
        val createdRecord = RemoteTaskRecord(
            task = Task(
                id = request.taskId,
                ownerScope = OwnerScope.Account(request.ownerId),
                title = request.draft.title,
                description = request.draft.description,
                priority = request.draft.priority,
                status = request.draft.status,
                dueDate = request.draft.dueDate,
                createdAt = request.clientCreatedAt,
                updatedAt = request.clientUpdatedAt,
                deletedAt = null,
                revision = 1L,
            ),
            serverUpdatedAt = timeProvider.now(),
            lastOperationId = request.operationId,
        )
        ownerTasks[request.taskId] = createdRecord
        return AppOutcome.Success(RemoteMutationOutcome.Committed(createdRecord))
    }

    override suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError> {
        guardAccess(ownerId)?.let { return AppOutcome.Failure(it) }
        return AppOutcome.Success(recordsByOwner[ownerId]?.get(taskId))
    }

    override suspend fun updateTask(
        request: ValidatedRemoteUpdateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        guardAccess(request.ownerId)?.let { return AppOutcome.Failure(it) }
        val ownerTasks = recordsByOwner[request.ownerId]
        val existing = ownerTasks?.get(request.taskId)
            ?: return AppOutcome.Failure(RemoteTaskError.NotFound(request.taskId))

        if (existing.lastOperationId == request.operationId) {
            return AppOutcome.Success(RemoteMutationOutcome.Committed(existing))
        }
        if (existing.task.revision != request.expectedRevision) {
            return AppOutcome.Success(RemoteMutationOutcome.Conflict(existing))
        }
        val updated = existing.copy(
            task = existing.task.copy(
                title = request.draft.title,
                description = request.draft.description,
                priority = request.draft.priority,
                status = request.draft.status,
                dueDate = request.draft.dueDate,
                updatedAt = request.clientUpdatedAt,
                revision = existing.task.revision + 1L,
            ),
            serverUpdatedAt = timeProvider.now(),
            lastOperationId = request.operationId,
        )
        ownerTasks[request.taskId] = updated
        return AppOutcome.Success(RemoteMutationOutcome.Committed(updated))
    }

    override suspend fun deleteTask(
        request: ValidatedRemoteDeleteRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        guardAccess(request.ownerId)?.let { return AppOutcome.Failure(it) }
        val ownerTasks = recordsByOwner[request.ownerId]
        val existing = ownerTasks?.get(request.taskId)
            ?: return AppOutcome.Failure(RemoteTaskError.NotFound(request.taskId))

        if (existing.lastOperationId == request.operationId) {
            return AppOutcome.Success(RemoteMutationOutcome.Committed(existing))
        }
        if (existing.task.revision != request.expectedRevision) {
            return AppOutcome.Success(RemoteMutationOutcome.Conflict(existing))
        }
        val tombstoned = existing.copy(
            task = existing.task.copy(
                updatedAt = request.deletedAt,
                deletedAt = request.deletedAt,
                revision = existing.task.revision + 1L,
            ),
            serverUpdatedAt = timeProvider.now(),
            lastOperationId = request.operationId,
        )
        ownerTasks[request.taskId] = tombstoned
        return AppOutcome.Success(RemoteMutationOutcome.Committed(tombstoned))
    }

    override suspend fun fetchChanges(
        ownerId: String,
        decodedCursor: DecodedRemoteCursor?,
        pageSize: Int,
        retentionHorizonDays: Int?,
    ): AppOutcome<RemoteChangePage, RemoteTaskError> {
        guardAccess(ownerId)?.let { return AppOutcome.Failure(it) }
        if (decodedCursor != null &&
            cursorCodec.isStale(decodedCursor, timeProvider.now(), retentionHorizonDays)
        ) {
            return AppOutcome.Success(
                RemoteChangePage(
                    records = emptyList(),
                    nextCursor = null,
                    hasMore = false,
                    requiresFullResync = true,
                ),
            )
        }

        val ordered = (recordsByOwner[ownerId]?.values ?: emptyList())
            .sortedWith(compareBy<RemoteTaskRecord> { it.serverUpdatedAt }.thenBy { it.task.id })
            .filter { record ->
                if (decodedCursor == null) {
                    true
                } else {
                    record.serverUpdatedAt.isAfter(decodedCursor.serverUpdatedAt) ||
                        (
                            record.serverUpdatedAt == decodedCursor.serverUpdatedAt &&
                                record.task.id > decodedCursor.taskId
                            )
                }
            }

        val pageRecords = ordered.take(pageSize)
        val hasMore = ordered.size > pageSize
        val nextCursor = pageRecords.lastOrNull()?.let {
            cursorCodec.encode(it.serverUpdatedAt, it.task.id)
        } ?: decodedCursor?.let { cursorCodec.encode(it.serverUpdatedAt, it.taskId) }

        return AppOutcome.Success(
            RemoteChangePage(
                records = pageRecords,
                nextCursor = nextCursor,
                hasMore = hasMore,
                requiresFullResync = false,
            ),
        )
    }

    override suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String?,
        pageSize: Int,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError> {
        guardAccess(ownerId)?.let { return AppOutcome.Failure(it) }
        val ordered = (recordsByOwner[ownerId]?.values ?: emptyList())
            .sortedBy { it.task.id }
            .filter { pageToken == null || it.task.id > pageToken }

        val pageRecords = ordered.take(pageSize)
        val hasMore = ordered.size > pageSize
        val nextToken = if (hasMore) pageRecords.lastOrNull()?.task?.id else null

        return AppOutcome.Success(
            RemoteSnapshotPage(
                records = pageRecords,
                nextPageToken = nextToken,
                hasMore = hasMore,
            ),
        )
    }

    override suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError> {
        guardAccess(ownerId)?.let { return AppOutcome.Failure(it) }
        recordsByOwner.remove(ownerId)
        return AppOutcome.Success(Unit)
    }

    private fun guardAccess(requestedOwnerId: String): RemoteTaskError? {
        if (!isConfigured) return RemoteTaskError.FirebaseNotConfigured
        nextForcedError?.let { error ->
            nextForcedError = null
            return error
        }
        val uid = authenticatedUserId ?: return RemoteTaskError.Unauthenticated
        if (uid != requestedOwnerId) return RemoteTaskError.PermissionDenied
        return null
    }
}
