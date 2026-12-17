package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class UpdateTaskAndStatusUseCaseTest {
    private val repository = FakeTaskRepository()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-17T08:00:00Z"))
    private val validator = TaskValidator()
    private val updateTaskUseCase = UpdateTaskUseCase(repository, validator, timeProvider)
    private val updateStatusUseCase = UpdateTaskStatusUseCase(repository, validator, timeProvider)

    private val existingTask = Task(
        id = "task-1",
        ownerScope = OwnerScope.Account("user-1"),
        title = "Original title",
        description = "Original description",
        priority = TaskPriority.MEDIUM,
        status = TaskStatus.TODO,
        dueDate = LocalDate.of(2026, 12, 20),
        createdAt = Instant.parse("2026-12-17T08:00:00Z"),
        updatedAt = Instant.parse("2026-12-17T08:00:00Z"),
        deletedAt = null,
        revision = 1L,
    )

    @Test
    fun `FR-004 US1 updates valid task fields and advances updatedAt`() = runTest {
        repository.seed(existingTask)
        val later = timeProvider.advanceBySeconds(120)

        val result = updateTaskUseCase(
            ownerScope = OwnerScope.Account("user-1"),
            taskId = "task-1",
            draft = TaskDraft(
                title = "  Updated title  ",
                description = "Updated details",
                priority = TaskPriority.HIGH,
                status = TaskStatus.IN_PROGRESS,
                dueDate = LocalDate.of(2026, 12, 25),
            ),
        )

        val expected = existingTask.copy(
            title = "Updated title",
            description = "Updated details",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = LocalDate.of(2026, 12, 25),
            updatedAt = later,
        )
        assertEquals(AppOutcome.Success(expected), result)
        assertEquals(listOf(expected), repository.snapshotAll())
    }

    @Test
    fun `FR-005 US3 SC-004 invalid update preserves previously saved valid task`() = runTest {
        repository.seed(existingTask)
        timeProvider.advanceBySeconds(60)

        val result = updateTaskUseCase(
            ownerScope = OwnerScope.Account("user-1"),
            taskId = "task-1",
            draft = TaskDraft(title = "   "),
        )

        assertEquals(AppOutcome.Failure(TaskError.Validation.BlankTitle), result)
        assertEquals(listOf(existingTask), repository.snapshotAll())
    }

    @Test
    fun `FR-004 US1 updates task status and returns NotFound for missing task`() = runTest {
        repository.seed(existingTask)
        val later = timeProvider.advanceBySeconds(30)

        val updated = updateStatusUseCase(
            ownerScope = OwnerScope.Account("user-1"),
            taskId = "task-1",
            status = TaskStatus.COMPLETED,
        )
        val missing = updateStatusUseCase(
            ownerScope = OwnerScope.Account("user-1"),
            taskId = "missing",
            status = TaskStatus.COMPLETED,
        )

        assertEquals(
            AppOutcome.Success(existingTask.copy(status = TaskStatus.COMPLETED, updatedAt = later)),
            updated,
        )
        assertEquals(AppOutcome.Failure(TaskError.NotFound("missing")), missing)
    }
}
