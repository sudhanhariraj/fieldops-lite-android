package com.harid.fieldopslite.feature.task.data

import com.harid.fieldopslite.feature.task.data.datasource.TaskLocalDataSource
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** Hand-written in-memory fake [TaskLocalDataSource] for repository unit tests. */
class FakeTaskLocalDataSource : TaskLocalDataSource {
    private val tasksFlow = MutableStateFlow<List<Task>>(emptyList())
    private val pendingFlow = MutableStateFlow<List<PendingChange>>(emptyList())
    private val metadataMap = mutableMapOf<OwnerScope.Account, SyncMetadata>()
    private var sequenceCounter = 0L

    var exceptionToThrow: Throwable? = null

    fun snapshotAllTasks(): List<Task> = tasksFlow.value

    fun snapshotAllPendingChanges(): List<PendingChange> = pendingFlow.value

    private fun checkError() {
        exceptionToThrow?.let { throw it }
    }

    override fun observeActiveTasks(ownerScope: OwnerScope): Flow<List<Task>> = tasksFlow.map { tasks ->
        checkError()
        tasks.filter { it.ownerScope == ownerScope && it.deletedAt == null }
    }

    override fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<Task?> = tasksFlow.map { tasks ->
        checkError()
        tasks.firstOrNull { it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null }
    }

    override suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Task? {
        checkError()
        return tasksFlow.value.firstOrNull {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
    }

    override suspend fun createTaskAtomically(
        task: Task,
        outboxOperationId: String,
    ): Task {
        checkError()
        tasksFlow.value = tasksFlow.value + task
        if (task.ownerScope is OwnerScope.Account) {
            sequenceCounter += 1
            pendingFlow.value = pendingFlow.value + PendingChange(
                operationId = outboxOperationId,
                ownerScope = task.ownerScope,
                taskId = task.id,
                operationType = PendingOperationType.CREATE,
                baseRevision = task.revision,
                sequenceNumber = sequenceCounter,
                title = task.title,
                description = task.description,
                priority = task.priority,
                status = task.status,
                dueDate = task.dueDate,
                deletedAt = null,
                createdAt = task.createdAt,
                updatedAt = task.updatedAt,
            )
        }
        return task
    }

    override suspend fun updateTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        outboxOperationId: String,
        transform: (Task) -> Task,
    ): Task? {
        checkError()
        val current = tasksFlow.value
        val index = current.indexOfFirst {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        if (index < 0) return null
        val updated = transform(current[index]).copy(updatedAt = updatedAt)
        tasksFlow.value = current.toMutableList().apply { set(index, updated) }
        if (ownerScope is OwnerScope.Account) {
            val existingIndex = pendingFlow.value.indexOfFirst {
                it.ownerScope == ownerScope &&
                    it.taskId == taskId &&
                    it.syncStatus == PendingChangeStatus.PENDING
            }
            if (existingIndex >= 0) {
                val existing = pendingFlow.value[existingIndex]
                val coalesced = existing.copy(
                    title = updated.title,
                    description = updated.description,
                    priority = updated.priority,
                    status = updated.status,
                    dueDate = updated.dueDate,
                    updatedAt = updatedAt,
                )
                pendingFlow.value = pendingFlow.value.toMutableList().apply { set(existingIndex, coalesced) }
            } else {
                sequenceCounter += 1
                pendingFlow.value = pendingFlow.value + PendingChange(
                    operationId = outboxOperationId,
                    ownerScope = ownerScope,
                    taskId = taskId,
                    operationType = PendingOperationType.UPDATE,
                    baseRevision = updated.revision,
                    sequenceNumber = sequenceCounter,
                    title = updated.title,
                    description = updated.description,
                    priority = updated.priority,
                    status = updated.status,
                    dueDate = updated.dueDate,
                    deletedAt = null,
                    createdAt = updatedAt,
                    updatedAt = updatedAt,
                )
            }
        }
        return updated
    }

    override suspend fun deleteTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
        outboxOperationId: String,
    ): Boolean {
        checkError()
        val current = tasksFlow.value
        val index = current.indexOfFirst {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        if (index < 0) return false
        val target = current[index]
        tasksFlow.value = current.toMutableList().apply {
            set(index, target.copy(updatedAt = deletedAt, deletedAt = deletedAt))
        }
        if (ownerScope is OwnerScope.Account) {
            val existingIndex = pendingFlow.value.indexOfFirst {
                it.ownerScope == ownerScope &&
                    it.taskId == taskId &&
                    it.syncStatus == PendingChangeStatus.PENDING
            }
            if (existingIndex >= 0) {
                val existing = pendingFlow.value[existingIndex]
                if (existing.operationType == PendingOperationType.CREATE) {
                    pendingFlow.value = pendingFlow.value.toMutableList().apply { removeAt(existingIndex) }
                } else {
                    val superseded = existing.copy(
                        operationType = PendingOperationType.DELETE,
                        title = null,
                        description = null,
                        priority = null,
                        status = null,
                        dueDate = null,
                        deletedAt = deletedAt,
                        updatedAt = deletedAt,
                    )
                    pendingFlow.value = pendingFlow.value.toMutableList().apply { set(existingIndex, superseded) }
                }
            } else {
                sequenceCounter += 1
                pendingFlow.value = pendingFlow.value + PendingChange(
                    operationId = outboxOperationId,
                    ownerScope = ownerScope,
                    taskId = taskId,
                    operationType = PendingOperationType.DELETE,
                    baseRevision = target.revision,
                    sequenceNumber = sequenceCounter,
                    title = null,
                    description = null,
                    priority = null,
                    status = null,
                    dueDate = null,
                    deletedAt = deletedAt,
                    createdAt = deletedAt,
                    updatedAt = deletedAt,
                )
            }
        }
        return true
    }

    override fun observePendingChanges(ownerScope: OwnerScope): Flow<List<PendingChange>> = pendingFlow.map { list ->
        checkError()
        when (ownerScope) {
            OwnerScope.DeviceLocal -> emptyList()
            is OwnerScope.Account -> list.filter { it.ownerScope == ownerScope }.sortedBy { it.sequenceNumber }
        }
    }

    override suspend fun getPendingChanges(ownerScope: OwnerScope): List<PendingChange> {
        checkError()
        return when (ownerScope) {
            OwnerScope.DeviceLocal -> emptyList()
            is OwnerScope.Account ->
                pendingFlow.value
                    .filter { it.ownerScope == ownerScope }
                    .sortedBy { it.sequenceNumber }
        }
    }

    override suspend fun getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadata? {
        checkError()
        return metadataMap[ownerScope]
    }

    override suspend fun saveSyncMetadata(metadata: SyncMetadata): SyncMetadata {
        checkError()
        metadataMap[metadata.ownerScope] = metadata
        return metadata
    }
}
