package com.harid.fieldopslite.feature.task.data.repository

import android.database.sqlite.SQLiteException
import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.data.FakeTaskLocalDataSource
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.TestDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class RoomTaskRepositoryTest {
    private val localDataSource = FakeTaskLocalDataSource()
    private val idGenerator = FakeIdGenerator("op")
    private val repository = RoomTaskRepository(
        localDataSource = localDataSource,
        idGenerator = idGenerator,
        queryEvaluator = TaskQueryEvaluator(),
        dispatcherProvider = TestDispatcherProvider(),
    )
    private val account = OwnerScope.Account("user-1")
    private val t0 = Instant.parse("2026-12-17T08:00:00Z")
    private val t1 = Instant.parse("2026-12-17T08:05:00Z")

    private fun sampleTask(
        id: String = "task-1",
        ownerScope: OwnerScope = account,
        revision: Long = 0L,
    ) = Task(
        id = id,
        ownerScope = ownerScope,
        title = "Inspect meter",
        description = "Zone A",
        priority = TaskPriority.MEDIUM,
        status = TaskStatus.TODO,
        dueDate = LocalDate.of(2026, 12, 24),
        createdAt = t0,
        updatedAt = t0,
        deletedAt = null,
        revision = revision,
    )

    @Test
    fun `FR-004 FR-009 US1 SC-001 SC-003 creates updates and soft-deletes account tasks with atomic outbox`() = runTest {
        val task = sampleTask()
        val created = repository.createTask(account, task)
        assertEquals(AppOutcome.Success(task), created)
        assertEquals(1, localDataSource.snapshotAllPendingChanges().size)
        assertEquals(PendingOperationType.CREATE, localDataSource.snapshotAllPendingChanges().first().operationType)

        val updated = repository.updateTask(account, "task-1", t1) {
            it.copy(status = TaskStatus.COMPLETED)
        }
        assertEquals(AppOutcome.Success(task.copy(status = TaskStatus.COMPLETED, updatedAt = t1)), updated)
        assertEquals(1, localDataSource.snapshotAllPendingChanges().size)
        assertEquals(PendingOperationType.CREATE, localDataSource.snapshotAllPendingChanges().first().operationType)

        repository.observeTasks(account).test {
            assertEquals(
                AppOutcome.Success(listOf(task.copy(status = TaskStatus.COMPLETED, updatedAt = t1))),
                awaitItem(),
            )
            val deleted = repository.deleteTask(account, "task-1", t1.plusSeconds(10))
            assertEquals(AppOutcome.Success(Unit), deleted)
            assertEquals(AppOutcome.Success(emptyList<Task>()), awaitItem())
        }
    }

    @Test
    fun `FR-011 US3 maps SQLiteException to StorageFailure without leaking framework exception`() = runTest {
        localDataSource.exceptionToThrow = SQLiteException("constraint failed")

        val createResult = repository.createTask(account, sampleTask())
        val getResult = repository.getTaskById(account, "task-1")

        assertEquals(AppOutcome.Failure(TaskError.StorageFailure), createResult)
        assertEquals(AppOutcome.Failure(TaskError.StorageFailure), getResult)
    }
}
