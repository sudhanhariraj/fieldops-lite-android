package com.harid.fieldopslite.feature.task.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class ObserveAndGetTasksUseCaseTest {
    private val taskRepository = FakeTaskRepository()
    private val outboxRepository = FakeTaskOutboxRepository()
    private val validator = TaskValidator()
    private val observeTasks = ObserveTasksUseCase(taskRepository, validator)
    private val observeTaskById = ObserveTaskByIdUseCase(taskRepository, validator)
    private val getTaskById = GetTaskByIdUseCase(taskRepository, validator)
    private val observePendingChanges = ObservePendingChangesUseCase(outboxRepository, validator)

    private val account = OwnerScope.Account("user-1")
    private val now = Instant.parse("2026-12-17T08:00:00Z")

    private fun task(id: String) = Task(
        id = id,
        ownerScope = account,
        title = "Task $id",
        description = "",
        priority = TaskPriority.MEDIUM,
        status = TaskStatus.TODO,
        dueDate = null,
        createdAt = now,
        updatedAt = now,
        deletedAt = null,
        revision = 0L,
    )

    @Test
    fun `FR-004 FR-006 US2 SC-001 observes task mutations reactively and rejects invalid owner`() = runTest {
        observeTasks(OwnerScope.Account("  "), TaskQuery()).test {
            assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidOwnerScope), awaitItem())
            awaitComplete()
        }

        val initial = task("t1")
        val added = task("t2")
        taskRepository.seed(initial)

        observeTasks(account, TaskQuery()).test {
            assertEquals(AppOutcome.Success(listOf(initial)), awaitItem())
            taskRepository.createTask(account, added)
            assertEquals(AppOutcome.Success(listOf(initial, added)), awaitItem())
        }
    }

    @Test
    fun `FR-004 FR-008 US2 gets and observes single task by id and returns NotFound when deleted`() = runTest {
        val sample = task("t1")
        taskRepository.seed(sample)

        assertEquals(AppOutcome.Success(sample), getTaskById(account, " t1 "))
        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidTaskId), getTaskById(account, " "))

        observeTaskById(account, "t1").test {
            assertEquals(AppOutcome.Success(sample), awaitItem())
            taskRepository.deleteTask(account, "t1", now.plusSeconds(5))
            assertEquals(AppOutcome.Failure(TaskError.NotFound("t1")), awaitItem())
        }
    }

    @Test
    fun `FR-009 FR-012 US2 observes pending changes for valid account`() = runTest {
        val change = PendingChange(
            operationId = "op-1",
            ownerScope = account,
            taskId = "t1",
            operationType = PendingOperationType.CREATE,
            baseRevision = 0L,
            sequenceNumber = 1L,
            title = "Task t1",
            description = "",
            priority = TaskPriority.MEDIUM,
            status = TaskStatus.TODO,
            dueDate = null,
            deletedAt = null,
            createdAt = now,
            updatedAt = now,
        )
        outboxRepository.setPendingChanges(listOf(change))

        observePendingChanges(account).test {
            assertEquals(AppOutcome.Success(listOf(change)), awaitItem())
        }
    }
}
