package com.harid.fieldopslite.feature.sync.data.local

import androidx.room.withTransaction
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.sync.data.local.dao.ConflictSnapshotDao
import com.harid.fieldopslite.feature.sync.data.mapper.SyncErrorMapper
import com.harid.fieldopslite.feature.sync.data.mapper.toDomain
import com.harid.fieldopslite.feature.sync.data.mapper.toEntity
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.task.data.local.dao.PendingChangeDao
import com.harid.fieldopslite.feature.task.data.local.dao.SyncMetadataDao
import com.harid.fieldopslite.feature.task.data.local.dao.TaskDao
import com.harid.fieldopslite.feature.task.data.local.entity.SyncMetadataEntity
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.data.mapper.toDomain
import com.harid.fieldopslite.feature.task.data.mapper.toEntity
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Room-backed transactional [SyncLocalStore] preserving local authority and permanent tombstones. */
@Singleton
class RoomSyncLocalStore
@Inject
constructor(
    private val database: FieldOpsDatabase,
    private val taskDao: TaskDao,
    private val pendingChangeDao: PendingChangeDao,
    private val syncMetadataDao: SyncMetadataDao,
    private val conflictSnapshotDao: ConflictSnapshotDao,
    private val dispatcherProvider: DispatcherProvider,
) : SyncLocalStore {
    override fun observeConflicts(ownerScope: OwnerScope): Flow<List<ConflictSnapshot>> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(emptyList())
        }
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return conflictSnapshotDao.observeByOwner(ownerKey)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatcherProvider.io)
    }

    override fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<ConflictSnapshot?> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(null)
        }
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return conflictSnapshotDao.observeByOwnerAndTask(ownerKey, taskId)
            .map { it?.toDomain() }
            .flowOn(dispatcherProvider.io)
    }

    override fun observeSyncMetadata(ownerScope: OwnerScope): Flow<SyncMetadataSnapshot?> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(null)
        }
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return syncMetadataDao.observeByOwner(ownerKey)
            .map { it?.toSnapshot() }
            .flowOn(dispatcherProvider.io)
    }

    override suspend fun getSyncMetadata(
        ownerScope: OwnerScope.Account,
    ): SyncMetadataSnapshot? = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        syncMetadataDao.getByOwner(ownerKey)?.toSnapshot()
    }

    override suspend fun saveSyncStatus(
        ownerScope: OwnerScope.Account,
        status: SyncMetadataStatus,
        lastError: SyncError?,
        now: Instant,
    ) = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val existing = syncMetadataDao.getByOwner(ownerKey)
            val entity = SyncMetadataEntity(
                ownerKey = ownerKey,
                lastSuccessfulSyncEpochMs = existing?.lastSuccessfulSyncEpochMs,
                remoteCursor = existing?.remoteCursor,
                updatedAtEpochMs = now.toEpochMilli(),
                lastSyncStatus = status.name,
                lastSyncError = SyncErrorMapper.toStorageCode(lastError),
            )
            syncMetadataDao.upsert(entity)
        }
    }

    override suspend fun getActionablePendingChanges(
        ownerScope: OwnerScope.Account,
    ): List<PendingChange> = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        pendingChangeDao.getByOwner(ownerKey).map { it.toDomain() }
    }

    override suspend fun getTaskIncludingDeleted(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Task? = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        taskDao.getTaskIncludingDeleted(ownerKey, taskId)?.toDomain()
    }

    override suspend fun hasConflict(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Boolean = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        conflictSnapshotDao.getByOwnerAndTask(ownerKey, taskId) != null
    }

    override suspend fun markOperationInFlight(
        operationId: String,
        updatedAt: Instant,
    ) = withContext(dispatcherProvider.io) {
        database.withTransaction {
            // Preserve current attemptCount by reading or updating via DAO query
            val allOp = pendingChangeDao.getMaxSequenceNumber()
            if (allOp >= 0L) {
                // Use existing entity if found via direct status update; keep attempt count untouched
                updateInFlightIfPresent(operationId, updatedAt)
            }
        }
    }

    override suspend fun acknowledgePushSuccess(
        ownerScope: OwnerScope.Account,
        operationId: String,
        taskId: String,
        committedRevision: Long,
    ) = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            pendingChangeDao.deleteByOperationId(operationId)
            val existingTask = taskDao.getTaskIncludingDeleted(ownerKey, taskId)?.toDomain()
            if (existingTask != null) {
                taskDao.updateTask(existingTask.copy(revision = committedRevision).toEntity())
            }
        }
    }

    override suspend fun recordPushFailure(
        operationId: String,
        updatedAt: Instant,
    ) = withContext(dispatcherProvider.io) {
        database.withTransaction {
            val allMatching = findPendingByOperationId(operationId)
            if (allMatching != null) {
                pendingChangeDao.updateStatusAndAttempts(
                    operationId = operationId,
                    syncStatus = PendingChangeStatus.FAILED.name,
                    attemptCount = allMatching.attemptCount + 1,
                    updatedAtEpochMs = updatedAt.toEpochMilli(),
                )
            }
        }
    }

    override suspend fun recordConflictAndClearOutbox(
        ownerScope: OwnerScope.Account,
        conflictId: String,
        operationIdToClear: String?,
        remoteRecord: RemoteTaskRecord,
        detectedAt: Instant,
    ) = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val localTask = taskDao.getTaskIncludingDeleted(ownerKey, remoteRecord.task.id)?.toDomain()
                ?: remoteRecord.task
            val existingConflict = conflictSnapshotDao.getByOwnerAndTask(ownerKey, remoteRecord.task.id)
            val resolvedId = existingConflict?.conflictId ?: conflictId
            conflictSnapshotDao.upsert(
                ConflictSnapshot(
                    conflictId = resolvedId,
                    ownerScope = ownerScope,
                    taskId = remoteRecord.task.id,
                    localTask = localTask,
                    remoteRecord = remoteRecord,
                    detectedAt = detectedAt,
                ).toEntity(),
            )
            if (operationIdToClear != null) {
                pendingChangeDao.deleteByOperationId(operationIdToClear)
            }
        }
    }

    override suspend fun applyPulledPage(
        ownerScope: OwnerScope.Account,
        records: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            applyRecordsInsideTx(ownerScope, ownerKey, records, nextCursor, conflictIdGenerator, now)
        }
    }

    override suspend fun applyFullSnapshotRecovery(
        ownerScope: OwnerScope.Account,
        remoteRecords: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val pageStats = applyRecordsInsideTx(
                ownerScope = ownerScope,
                ownerKey = ownerKey,
                records = remoteRecords,
                nextCursor = nextCursor,
                conflictIdGenerator = conflictIdGenerator,
                now = now,
            )
            val remoteIds = remoteRecords.mapTo(hashSetOf()) { it.task.id }
            var reconciledDeletes = 0
            val localTasks = taskDao.getAllTasksForOwner(ownerKey).map { it.toDomain() }
            for (localTask in localTasks) {
                if (localTask.id in remoteIds) continue
                if (conflictSnapshotDao.getByOwnerAndTask(ownerKey, localTask.id) != null) continue
                val pending = pendingChangeDao.findAnyForTask(ownerKey, localTask.id)
                if (pending == null && localTask.revision >= 1L && localTask.deletedAt == null) {
                    taskDao.updateTask(localTask.copy(deletedAt = now, updatedAt = now).toEntity())
                    reconciledDeletes += 1
                }
            }
            PullPageApplyStats(
                appliedCount = pageStats.appliedCount + reconciledDeletes,
                conflictCount = pageStats.conflictCount,
            )
        }
    }

    override suspend fun markSyncCompleted(
        ownerScope: OwnerScope.Account,
        lastSuccessfulSyncAt: Instant,
    ) = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val existing = syncMetadataDao.getByOwner(ownerKey)
            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    ownerKey = ownerKey,
                    lastSuccessfulSyncEpochMs = lastSuccessfulSyncAt.toEpochMilli(),
                    remoteCursor = existing?.remoteCursor,
                    updatedAtEpochMs = lastSuccessfulSyncAt.toEpochMilli(),
                    lastSyncStatus = SyncMetadataStatus.SYNCED.name,
                    lastSyncError = null,
                ),
            )
        }
    }

    override suspend fun resolveConflictAtomically(
        ownerScope: OwnerScope.Account,
        taskId: String,
        choice: ConflictResolutionChoice,
        newOperationId: String,
        newTaskId: String,
        now: Instant,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError> = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val existingEntity = conflictSnapshotDao.getByOwnerAndTask(ownerKey, taskId)
                ?: return@withTransaction AppOutcome.Failure(ConflictResolutionError.ConflictNotFound)
            val conflict = existingEntity.toDomain()
            val nextSeq = pendingChangeDao.getMaxSequenceNumber() + 1L
            when (
                val planned = ConflictResolutionPlanner.plan(
                    conflict = conflict,
                    choice = choice,
                    newOperationId = newOperationId,
                    newTaskId = newTaskId,
                    nextSequenceNumber = nextSeq,
                    now = now,
                )
            ) {
                is AppOutcome.Failure -> planned
                is AppOutcome.Success -> {
                    val mutation = planned.value
                    taskDao.upsertTask(mutation.originalTaskToPersist.toEntity())
                    mutation.additionalNewTask?.let { newTask ->
                        taskDao.insertTask(newTask.toEntity())
                    }
                    conflictSnapshotDao.deleteByOwnerAndTask(ownerKey, taskId)
                    pendingChangeDao.findAnyForTask(ownerKey, taskId)?.let { stalePending ->
                        pendingChangeDao.deleteByOperationId(stalePending.operationId)
                    }
                    mutation.pendingChangeToUpsert?.let { pendingChange ->
                        pendingChangeDao.upsert(pendingChange.toEntity())
                    }
                    AppOutcome.Success(mutation.result)
                }
            }
        }
    }

    private suspend fun applyRecordsInsideTx(
        ownerScope: OwnerScope.Account,
        ownerKey: String,
        records: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats {
        var applied = 0
        var conflictCount = 0

        for (remoteRecord in records) {
            val taskId = remoteRecord.task.id
            if (conflictSnapshotDao.getByOwnerAndTask(ownerKey, taskId) != null) {
                continue
            }
            val pending = pendingChangeDao.findAnyForTask(ownerKey, taskId)?.toDomain()
            if (pending != null && pending.operationId != remoteRecord.lastOperationId) {
                val localTask = taskDao.getTaskIncludingDeleted(ownerKey, taskId)?.toDomain()
                    ?: fallbackTaskFromPending(pending, now)
                conflictSnapshotDao.upsert(
                    ConflictSnapshot(
                        conflictId = conflictIdGenerator(),
                        ownerScope = ownerScope,
                        taskId = taskId,
                        localTask = localTask,
                        remoteRecord = remoteRecord,
                        detectedAt = now,
                    ).toEntity(),
                )
                pendingChangeDao.deleteByOperationId(pending.operationId)
                conflictCount += 1
            } else {
                val existingLocal = taskDao.getTaskIncludingDeleted(ownerKey, taskId)?.toDomain()
                val taskToPersist = if (existingLocal?.deletedAt != null && remoteRecord.task.deletedAt == null) {
                    existingLocal
                } else {
                    remoteRecord.task
                }
                taskDao.upsertTask(taskToPersist.toEntity())
                applied += 1
            }
        }

        if (nextCursor != null) {
            val existing = syncMetadataDao.getByOwner(ownerKey)
            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    ownerKey = ownerKey,
                    lastSuccessfulSyncEpochMs = existing?.lastSuccessfulSyncEpochMs,
                    remoteCursor = nextCursor,
                    updatedAtEpochMs = now.toEpochMilli(),
                    lastSyncStatus = existing?.lastSyncStatus ?: SyncMetadataStatus.IDLE.name,
                    lastSyncError = existing?.lastSyncError,
                ),
            )
        }
        return PullPageApplyStats(appliedCount = applied, conflictCount = conflictCount)
    }

    private suspend fun updateInFlightIfPresent(operationId: String, updatedAt: Instant) {
        val existing = findPendingByOperationId(operationId) ?: return
        pendingChangeDao.updateStatusAndAttempts(
            operationId = operationId,
            syncStatus = PendingChangeStatus.IN_FLIGHT.name,
            attemptCount = existing.attemptCount,
            updatedAtEpochMs = updatedAt.toEpochMilli(),
        )
    }

    private suspend fun findPendingByOperationId(operationId: String): PendingChange? {
        val stmt = "SELECT * FROM pending_changes WHERE operation_id = ? LIMIT 1"
        val query = androidx.sqlite.db.SimpleSQLiteQuery(stmt, arrayOf(operationId))
        return database.query(query).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val ownerKey = cursor.getString(cursor.getColumnIndexOrThrow("owner_key"))
            val pending = pendingChangeDao.getByOwner(ownerKey)
            pending.firstOrNull { it.operationId == operationId }?.toDomain()
        }
    }

    override suspend fun clearAccountPartition(ownerScope: OwnerScope.Account) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        withContext(dispatcherProvider.io) {
            database.withTransaction {
                conflictSnapshotDao.deleteAllForOwner(ownerKey)
                pendingChangeDao.deleteAllForOwner(ownerKey)
                syncMetadataDao.deleteByOwner(ownerKey)
                taskDao.deleteAllForOwner(ownerKey)
            }
        }
    }

    private fun SyncMetadataEntity.toSnapshot(): SyncMetadataSnapshot {
        val status = runCatching { SyncMetadataStatus.valueOf(lastSyncStatus) }
            .getOrDefault(SyncMetadataStatus.IDLE)
        return SyncMetadataSnapshot(
            metadata = toDomain(),
            lastSyncStatus = status,
            lastError = SyncErrorMapper.fromStorageCode(lastSyncError),
        )
    }

    private fun fallbackTaskFromPending(pending: PendingChange, now: Instant): Task = Task(
        id = pending.taskId,
        ownerScope = pending.ownerScope,
        title = pending.title.orEmpty(),
        description = pending.description.orEmpty(),
        priority = pending.priority ?: TaskPriority.MEDIUM,
        status = pending.status ?: TaskStatus.TODO,
        dueDate = pending.dueDate,
        createdAt = pending.createdAt,
        updatedAt = pending.updatedAt,
        deletedAt = if (pending.operationType == PendingOperationType.DELETE) pending.deletedAt ?: now else null,
        revision = pending.baseRevision,
    )
}
