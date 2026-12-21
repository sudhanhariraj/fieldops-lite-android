package com.harid.fieldopslite.feature.task.data.datasource

import androidx.room.withTransaction
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.task.data.local.dao.PendingChangeDao
import com.harid.fieldopslite.feature.task.data.local.dao.SyncMetadataDao
import com.harid.fieldopslite.feature.task.data.local.dao.TaskDao
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.data.mapper.toDomain
import com.harid.fieldopslite.feature.task.data.mapper.toEntity
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/** Room-backed atomic [TaskLocalDataSource] with strict [OwnerScope] isolation. */
class RoomTaskLocalDataSource
@Inject
constructor(
    private val database: FieldOpsDatabase,
    private val taskDao: TaskDao,
    private val pendingChangeDao: PendingChangeDao,
    private val syncMetadataDao: SyncMetadataDao,
    private val outboxReconciler: OutboxReconciler,
    private val dispatcherProvider: DispatcherProvider,
) : TaskLocalDataSource {
    override fun observeActiveTasks(ownerScope: OwnerScope): Flow<List<Task>> {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return taskDao.observeActiveTasks(ownerKey)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(dispatcherProvider.io)
    }

    override fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<Task?> {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return taskDao.observeActiveTaskById(ownerKey, taskId)
            .map { it?.toDomain() }
            .flowOn(dispatcherProvider.io)
    }

    override suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Task? = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        taskDao.getActiveTaskById(ownerKey, taskId)?.toDomain()
    }

    override suspend fun createTaskAtomically(
        task: Task,
        outboxOperationId: String,
    ): Task = withContext(dispatcherProvider.io) {
        database.withTransaction {
            taskDao.insertTask(task.toEntity())
            if (task.ownerScope is OwnerScope.Account) {
                val nextSeq = pendingChangeDao.getMaxSequenceNumber() + 1L
                val action = outboxReconciler.reconcileOnCreate(
                    task = task,
                    operationId = outboxOperationId,
                    nextSequenceNumber = nextSeq,
                )
                applyOutboxAction(action)
            }
            task
        }
    }

    override suspend fun updateTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        outboxOperationId: String,
        transform: (Task) -> Task,
    ): Task? = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val currentEntity = taskDao.getActiveTaskById(ownerKey, taskId) ?: return@withTransaction null
            val current = currentEntity.toDomain()
            val updated = transform(current).copy(
                id = current.id,
                ownerScope = current.ownerScope,
                createdAt = current.createdAt,
                updatedAt = updatedAt,
                deletedAt = null,
            )
            taskDao.updateTask(updated.toEntity())
            if (ownerScope is OwnerScope.Account) {
                val existingPending = pendingChangeDao.findAnyForTask(
                    ownerKey = ownerKey,
                    taskId = taskId,
                )?.toDomain()
                val nextSeq = pendingChangeDao.getMaxSequenceNumber() + 1L
                val action = outboxReconciler.reconcileOnUpdate(
                    ownerScope = ownerScope,
                    updatedTask = updated,
                    existingPending = existingPending,
                    operationId = outboxOperationId,
                    nextSequenceNumber = nextSeq,
                    now = updatedAt,
                )
                applyOutboxAction(action)
            }
            updated
        }
    }

    override suspend fun deleteTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
        outboxOperationId: String,
    ): Boolean = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        database.withTransaction {
            val currentEntity = taskDao.getActiveTaskById(ownerKey, taskId) ?: return@withTransaction false
            val current = currentEntity.toDomain()
            val conflict = database.conflictSnapshotDao().getByOwnerAndTask(ownerKey, taskId)
            val baseTaskForDelete = if (conflict != null) {
                current.copy(revision = conflict.remoteRevision)
            } else {
                current
            }
            val tombstoned = baseTaskForDelete.copy(
                updatedAt = deletedAt,
                deletedAt = deletedAt,
            )
            taskDao.updateTask(tombstoned.toEntity())
            if (conflict != null) {
                database.conflictSnapshotDao().deleteByOwnerAndTask(ownerKey, taskId)
            }
            if (ownerScope is OwnerScope.Account) {
                val existingPending = pendingChangeDao.findAnyForTask(
                    ownerKey = ownerKey,
                    taskId = taskId,
                )?.toDomain()
                if (conflict?.remoteDeletedAtEpochMs != null) {
                    existingPending?.let { pendingChangeDao.deleteByOperationId(it.operationId) }
                } else {
                    val nextSeq = pendingChangeDao.getMaxSequenceNumber() + 1L
                    val action = outboxReconciler.reconcileOnDelete(
                        ownerScope = ownerScope,
                        deletedTask = tombstoned,
                        existingPending = existingPending,
                        operationId = outboxOperationId,
                        nextSequenceNumber = nextSeq,
                        deletedAt = deletedAt,
                    )
                    applyOutboxAction(action)
                }
            }
            true
        }
    }

    override fun observePendingChanges(ownerScope: OwnerScope): Flow<List<PendingChange>> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(emptyList())
        }
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        return pendingChangeDao.observeByOwner(ownerKey)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(dispatcherProvider.io)
    }

    override suspend fun getPendingChanges(ownerScope: OwnerScope): List<PendingChange> = withContext(dispatcherProvider.io) {
        if (ownerScope !is OwnerScope.Account) {
            return@withContext emptyList()
        }
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        pendingChangeDao.getByOwner(ownerKey).map { it.toDomain() }
    }

    override suspend fun getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadata? = withContext(dispatcherProvider.io) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        syncMetadataDao.getByOwner(ownerKey)?.toDomain()
    }

    override suspend fun saveSyncMetadata(metadata: SyncMetadata): SyncMetadata = withContext(dispatcherProvider.io) {
        syncMetadataDao.upsert(metadata.toEntity())
        metadata
    }

    private suspend fun applyOutboxAction(action: OutboxAction) {
        when (action) {
            OutboxAction.NoOp -> Unit
            is OutboxAction.Upsert -> pendingChangeDao.upsert(action.pendingChange.toEntity())
            is OutboxAction.DeleteByOperationId ->
                pendingChangeDao.deleteByOperationId(action.operationId)
        }
    }
}
