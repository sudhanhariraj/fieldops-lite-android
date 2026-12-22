package com.harid.fieldopslite.feature.sync.data.engine

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.data.local.ConflictResolutionPlanner
import com.harid.fieldopslite.feature.sync.data.local.PullPageApplyStats
import com.harid.fieldopslite.feature.sync.data.local.SyncLocalStore
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataSnapshot
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataStatus
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** In-memory test double for [SyncLocalStore] supporting unit tests without Room. */
class InMemorySyncLocalStore : SyncLocalStore {
    private val tasks = linkedMapOf<Pair<String, String>, Task>()
    private val pending = linkedMapOf<String, PendingChange>()
    private val conflicts = linkedMapOf<Pair<String, String>, ConflictSnapshot>()
    private val metadataByOwner = linkedMapOf<String, SyncMetadataSnapshot>()

    private val tasksVersion = MutableStateFlow(0)
    private val conflictsVersion = MutableStateFlow(0)
    private val metadataVersion = MutableStateFlow(0)

    fun seedTask(task: Task) {
        val ownerKey = OwnerScopeMapper.toStorageKey(task.ownerScope)
        tasks[ownerKey to task.id] = task
        tasksVersion.value += 1
    }

    fun seedPendingChange(change: PendingChange) {
        pending[change.operationId] = change
    }

    fun seedConflict(snapshot: ConflictSnapshot) {
        val ownerKey = OwnerScopeMapper.toStorageKey(snapshot.ownerScope)
        conflicts[ownerKey to snapshot.taskId] = snapshot
        conflictsVersion.value += 1
    }

    fun allTasksFor(ownerScope: OwnerScope): List<Task> {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        return tasks.filterKeys { it.first == key }.values.toList()
    }

    fun activeTasksFor(ownerScope: OwnerScope): List<Task> = allTasksFor(ownerScope).filter { it.deletedAt == null }

    fun allPendingFor(ownerScope: OwnerScope.Account): List<PendingChange> = pending.values.filter { it.ownerScope == ownerScope }.sortedBy { it.sequenceNumber }

    fun allConflictsFor(ownerScope: OwnerScope.Account): List<ConflictSnapshot> {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        return conflicts.filterKeys { it.first == key }.values.toList()
    }

    override fun observeConflicts(ownerScope: OwnerScope): Flow<List<ConflictSnapshot>> {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        return conflictsVersion.map {
            if (ownerScope !is OwnerScope.Account) {
                emptyList()
            } else {
                conflicts.filterKeys { it.first == key }.values.toList()
            }
        }
    }

    override fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<ConflictSnapshot?> {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        return conflictsVersion.map {
            if (ownerScope !is OwnerScope.Account) null else conflicts[key to taskId]
        }
    }

    override fun observeSyncMetadata(ownerScope: OwnerScope): Flow<SyncMetadataSnapshot?> {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        return metadataVersion.map {
            if (ownerScope !is OwnerScope.Account) null else metadataByOwner[key]
        }
    }

    override suspend fun getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadataSnapshot? = metadataByOwner[OwnerScopeMapper.toStorageKey(ownerScope)]

    override suspend fun saveSyncStatus(
        ownerScope: OwnerScope.Account,
        status: SyncMetadataStatus,
        lastError: SyncError?,
        now: Instant,
    ) {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        val existing = metadataByOwner[key]
        val baseMeta = existing?.metadata ?: SyncMetadata(
            ownerScope = ownerScope,
            lastSuccessfulSyncAt = null,
            remoteCursor = null,
            updatedAt = now,
        )
        metadataByOwner[key] = SyncMetadataSnapshot(
            metadata = baseMeta.copy(updatedAt = now),
            lastSyncStatus = status,
            lastError = lastError,
        )
        metadataVersion.value += 1
    }

    override suspend fun getActionablePendingChanges(
        ownerScope: OwnerScope.Account,
    ): List<PendingChange> = pending.values
        .filter { it.ownerScope == ownerScope }
        .sortedBy { it.sequenceNumber }

    override suspend fun getTaskIncludingDeleted(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Task? = tasks[OwnerScopeMapper.toStorageKey(ownerScope) to taskId]

    override suspend fun hasConflict(
        ownerScope: OwnerScope.Account,
        taskId: String,
    ): Boolean = (OwnerScopeMapper.toStorageKey(ownerScope) to taskId) in conflicts

    override suspend fun markOperationInFlight(operationId: String, updatedAt: Instant) {
        val current = pending[operationId] ?: return
        pending[operationId] = current.copy(
            syncStatus = PendingChangeStatus.IN_FLIGHT,
            updatedAt = updatedAt,
        )
    }

    override suspend fun acknowledgePushSuccess(
        ownerScope: OwnerScope.Account,
        operationId: String,
        taskId: String,
        committedRevision: Long,
    ) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        pending.remove(operationId)
        val existing = tasks[ownerKey to taskId]
        if (existing != null) {
            tasks[ownerKey to taskId] = existing.copy(revision = committedRevision)
            tasksVersion.value += 1
        }
    }

    override suspend fun recordPushFailure(operationId: String, updatedAt: Instant) {
        val current = pending[operationId] ?: return
        pending[operationId] = current.copy(
            attemptCount = current.attemptCount + 1,
            syncStatus = PendingChangeStatus.FAILED,
            updatedAt = updatedAt,
        )
    }

    override suspend fun recordConflictAndClearOutbox(
        ownerScope: OwnerScope.Account,
        conflictId: String,
        operationIdToClear: String?,
        remoteRecord: RemoteTaskRecord,
        detectedAt: Instant,
    ) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        val localTask = tasks[ownerKey to remoteRecord.task.id] ?: remoteRecord.task
        conflicts[ownerKey to remoteRecord.task.id] = ConflictSnapshot(
            conflictId = conflictId,
            ownerScope = ownerScope,
            taskId = remoteRecord.task.id,
            localTask = localTask,
            remoteRecord = remoteRecord,
            detectedAt = detectedAt,
        )
        if (operationIdToClear != null) {
            pending.remove(operationIdToClear)
        }
        conflictsVersion.value += 1
    }

    override suspend fun applyPulledPage(
        ownerScope: OwnerScope.Account,
        records: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        var applied = 0
        var conflictCount = 0

        for (remoteRecord in records) {
            val taskId = remoteRecord.task.id
            if ((ownerKey to taskId) in conflicts) continue

            val pendingForTask = pending.values.firstOrNull {
                it.ownerScope == ownerScope && it.taskId == taskId
            }
            if (pendingForTask != null && pendingForTask.operationId != remoteRecord.lastOperationId) {
                val localTask = tasks[ownerKey to taskId] ?: pendingToTaskFallback(pendingForTask, now)
                conflicts[ownerKey to taskId] = ConflictSnapshot(
                    conflictId = conflictIdGenerator(),
                    ownerScope = ownerScope,
                    taskId = taskId,
                    localTask = localTask,
                    remoteRecord = remoteRecord,
                    detectedAt = now,
                )
                pending.remove(pendingForTask.operationId)
                conflictCount += 1
            } else {
                val existingLocal = tasks[ownerKey to taskId]
                val mergedTask = if (existingLocal?.deletedAt != null && remoteRecord.task.deletedAt == null) {
                    // Preserve permanent local tombstone against stale non-deleted remote state
                    existingLocal
                } else {
                    remoteRecord.task
                }
                tasks[ownerKey to taskId] = mergedTask
                applied += 1
            }
        }

        if (nextCursor != null) {
            val existing = metadataByOwner[ownerKey]
            val meta = (existing?.metadata ?: SyncMetadata(ownerScope, null, null, now))
                .copy(remoteCursor = nextCursor, updatedAt = now)
            metadataByOwner[ownerKey] = SyncMetadataSnapshot(
                metadata = meta,
                lastSyncStatus = existing?.lastSyncStatus ?: SyncMetadataStatus.IDLE,
                lastError = existing?.lastError,
            )
            metadataVersion.value += 1
        }
        tasksVersion.value += 1
        if (conflictCount > 0) conflictsVersion.value += 1
        return PullPageApplyStats(appliedCount = applied, conflictCount = conflictCount)
    }

    override suspend fun applyFullSnapshotRecovery(
        ownerScope: OwnerScope.Account,
        remoteRecords: List<RemoteTaskRecord>,
        nextCursor: String?,
        conflictIdGenerator: () -> String,
        now: Instant,
    ): PullPageApplyStats {
        val pageStats = applyPulledPage(ownerScope, remoteRecords, nextCursor, conflictIdGenerator, now)
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        val remoteIds = remoteRecords.mapTo(hashSetOf()) { it.task.id }
        var extraApplied = 0

        for ((key, localTask) in tasks.toMap()) {
            if (key.first != ownerKey) continue
            if (localTask.id in remoteIds) continue
            if ((ownerKey to localTask.id) in conflicts) continue
            val hasPending = pending.values.any { it.ownerScope == ownerScope && it.taskId == localTask.id }
            if (!hasPending && localTask.revision >= 1L && localTask.deletedAt == null) {
                tasks[key] = localTask.copy(deletedAt = now, updatedAt = now)
                extraApplied += 1
            }
        }
        if (extraApplied > 0) tasksVersion.value += 1
        return PullPageApplyStats(
            appliedCount = pageStats.appliedCount + extraApplied,
            conflictCount = pageStats.conflictCount,
        )
    }

    override suspend fun markSyncCompleted(
        ownerScope: OwnerScope.Account,
        lastSuccessfulSyncAt: Instant,
    ) {
        val key = OwnerScopeMapper.toStorageKey(ownerScope)
        val existing = metadataByOwner[key]
        val meta = (existing?.metadata ?: SyncMetadata(ownerScope, null, null, lastSuccessfulSyncAt))
            .copy(lastSuccessfulSyncAt = lastSuccessfulSyncAt, updatedAt = lastSuccessfulSyncAt)
        metadataByOwner[key] = SyncMetadataSnapshot(
            metadata = meta,
            lastSyncStatus = SyncMetadataStatus.SYNCED,
            lastError = null,
        )
        metadataVersion.value += 1
    }

    override suspend fun resolveConflictAtomically(
        ownerScope: OwnerScope.Account,
        taskId: String,
        choice: ConflictResolutionChoice,
        newOperationId: String,
        newTaskId: String,
        now: Instant,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError> {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        val conflict = conflicts[ownerKey to taskId]
            ?: return AppOutcome.Failure(ConflictResolutionError.ConflictNotFound)
        val nextSeq = (pending.values.maxOfOrNull { it.sequenceNumber } ?: 0L) + 1L
        return when (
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
                tasks[ownerKey to taskId] = mutation.originalTaskToPersist
                mutation.additionalNewTask?.let { newTask ->
                    tasks[ownerKey to newTask.id] = newTask
                }
                conflicts.remove(ownerKey to taskId)
                pending.entries.removeAll { it.value.ownerScope == ownerScope && it.value.taskId == taskId }
                mutation.pendingChangeToUpsert?.let { up ->
                    pending[up.operationId] = up
                }
                tasksVersion.value += 1
                conflictsVersion.value += 1
                AppOutcome.Success(mutation.result)
            }
        }
    }

    override suspend fun clearAccountPartition(ownerScope: OwnerScope.Account) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        tasks.keys.removeAll { it.first == ownerKey }
        pending.entries.removeAll { it.value.ownerScope == ownerScope }
        conflicts.keys.removeAll { it.first == ownerKey }
        metadataByOwner.remove(ownerKey)
        tasksVersion.value += 1
        conflictsVersion.value += 1
        metadataVersion.value += 1
    }

    private fun pendingToTaskFallback(pending: PendingChange, now: Instant): Task = Task(
        id = pending.taskId,
        ownerScope = pending.ownerScope,
        title = pending.title.orEmpty(),
        description = pending.description.orEmpty(),
        priority = pending.priority ?: com.harid.fieldopslite.feature.task.domain.model.TaskPriority.MEDIUM,
        status = pending.status ?: com.harid.fieldopslite.feature.task.domain.model.TaskStatus.TODO,
        dueDate = pending.dueDate,
        createdAt = pending.createdAt,
        updatedAt = pending.updatedAt,
        deletedAt = if (pending.operationType == PendingOperationType.DELETE) pending.deletedAt ?: now else null,
        revision = pending.baseRevision,
    )
}
