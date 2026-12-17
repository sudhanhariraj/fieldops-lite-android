package com.harid.fieldopslite.feature.task.data.repository

import android.database.sqlite.SQLiteException
import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.data.FakeTaskLocalDataSource
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class RoomTaskOutboxRepositoryTest {
    private val localDataSource = FakeTaskLocalDataSource()
    private val repository = RoomTaskOutboxRepository(localDataSource)
    private val account = OwnerScope.Account("user-1")
    private val now = Instant.parse("2026-12-17T08:00:00Z")

    @Test
    fun `FR-009 FR-012 FR-014 observes owner pending changes and persists SyncMetadata`() = runTest {
        localDataSource.createTaskAtomically(
            task = Task(
                id = "task-local",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Local",
                description = "",
                priority = TaskPriority.LOW,
                status = TaskStatus.TODO,
                dueDate = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                revision = 0L,
            ),
            outboxOperationId = "op-unused",
        )
        localDataSource.createTaskAtomically(
            task = Task(
                id = "task-acc",
                ownerScope = account,
                title = "Account",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                revision = 0L,
            ),
            outboxOperationId = "op-acc",
        )

        repository.observePendingChanges(OwnerScope.DeviceLocal).test {
            assertEquals(AppOutcome.Success(emptyList<PendingChange>()), awaitItem())
            awaitComplete()
        }
        val accountPending = repository.getPendingChanges(account) as AppOutcome.Success
        assertEquals(1, accountPending.value.size)
        assertEquals("op-acc", accountPending.value.first().operationId)

        val metadata = SyncMetadata(
            ownerScope = account,
            lastSuccessfulSyncAt = now,
            remoteCursor = "cursor-1",
            updatedAt = now,
        )
        assertEquals(AppOutcome.Success(metadata), repository.saveSyncMetadata(metadata))
        assertEquals(AppOutcome.Success(metadata), repository.getSyncMetadata(account))
        assertEquals(AppOutcome.Success(null), repository.getSyncMetadata(OwnerScope.DeviceLocal))
    }

    @Test
    fun `FR-011 maps SQLiteException to StorageFailure on outbox and metadata calls`() = runTest {
        localDataSource.exceptionToThrow = SQLiteException("storage unavailable")

        assertEquals(AppOutcome.Failure(TaskError.StorageFailure), repository.getPendingChanges(account))
        assertEquals(AppOutcome.Failure(TaskError.StorageFailure), repository.getSyncMetadata(account))
    }
}
