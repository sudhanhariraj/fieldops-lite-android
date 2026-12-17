package com.harid.fieldopslite.feature.task.data.datasource

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Abstraction over local Room persistence so repository implementations can be unit-tested
 * with fast in-memory fakes while Room SQLite semantics are verified in instrumented tests.
 */
interface TaskLocalDataSource {
    fun observeActiveTasks(ownerScope: OwnerScope): Flow<List<Task>>

    fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<Task?>

    suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Task?

    suspend fun createTaskAtomically(
        task: Task,
        outboxOperationId: String,
    ): Task

    suspend fun updateTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        outboxOperationId: String,
        transform: (Task) -> Task,
    ): Task?

    suspend fun deleteTaskAtomically(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
        outboxOperationId: String,
    ): Boolean

    fun observePendingChanges(ownerScope: OwnerScope): Flow<List<PendingChange>>

    suspend fun getPendingChanges(ownerScope: OwnerScope): List<PendingChange>

    suspend fun getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadata?

    suspend fun saveSyncMetadata(metadata: SyncMetadata): SyncMetadata
}
