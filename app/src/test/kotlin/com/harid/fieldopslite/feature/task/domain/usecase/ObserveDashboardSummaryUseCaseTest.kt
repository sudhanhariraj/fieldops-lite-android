package com.harid.fieldopslite.feature.task.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ObserveDashboardSummaryUseCaseTest {
    private val repository = FakeTaskRepository()
    private val validator = TaskValidator()
    private val queryEvaluator = TaskQueryEvaluator()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-18T12:00:00Z"))
    private val observeTasksUseCase = ObserveTasksUseCase(repository, validator)
    private val useCase = ObserveDashboardSummaryUseCase(
        observeTasksUseCase = observeTasksUseCase,
        taskQueryEvaluator = queryEvaluator,
        timeProvider = timeProvider,
    )

    @Test
    fun `FR-001 US1 SC-002 computes total and per-status counts and top 5 due-dated incomplete tasks with overdue flags`() = runTest {
        repository.seed(
            task(id = "t-completed-overdue", status = TaskStatus.COMPLETED, dueDate = LocalDate.of(2026, 12, 10)),
            task(id = "t-undated-todo", status = TaskStatus.TODO, dueDate = null),
            task(id = "t-overdue-1", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 15)),
            task(id = "t-overdue-2", status = TaskStatus.IN_PROGRESS, dueDate = LocalDate.of(2026, 12, 17)),
            task(id = "t-today", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 18)),
            task(id = "t-future-1", status = TaskStatus.IN_PROGRESS, dueDate = LocalDate.of(2026, 12, 20)),
            task(id = "t-future-2", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 21)),
            task(id = "t-future-3", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 25)),
        )

        useCase(OwnerScope.DeviceLocal, ZoneOffset.UTC).test {
            val outcome = awaitItem() as AppOutcome.Success
            val summary = outcome.value

            assertEquals(8, summary.totalCount)
            assertEquals(5, summary.todoCount)
            assertEquals(2, summary.inProgressCount)
            assertEquals(1, summary.completedCount)
            assertEquals(2, summary.overdueCount)

            assertEquals(
                listOf("t-overdue-1", "t-overdue-2", "t-today", "t-future-1", "t-future-2"),
                summary.upcomingTasks.map { it.task.id },
            )
            assertTrue(summary.upcomingTasks[0].isOverdue)
            assertTrue(summary.upcomingTasks[1].isOverdue)
            assertFalse(summary.upcomingTasks[2].isOverdue)
            assertFalse(summary.upcomingTasks[3].isOverdue)
            assertFalse(summary.upcomingTasks[4].isOverdue)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-002 US1 counts all incomplete overdue tasks even when more than 5 due-dated tasks exist`() = runTest {
        repository.seed(
            task(id = "completed-past", status = TaskStatus.COMPLETED, dueDate = LocalDate.of(2026, 12, 1)),
            task(id = "o-1", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 10)),
            task(id = "o-2", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 11)),
            task(id = "o-3", status = TaskStatus.IN_PROGRESS, dueDate = LocalDate.of(2026, 12, 12)),
            task(id = "o-4", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 13)),
            task(id = "o-5", status = TaskStatus.IN_PROGRESS, dueDate = LocalDate.of(2026, 12, 14)),
            task(id = "o-6", status = TaskStatus.TODO, dueDate = LocalDate.of(2026, 12, 15)),
        )

        useCase(OwnerScope.DeviceLocal, ZoneOffset.UTC).test {
            val outcome = awaitItem() as AppOutcome.Success
            assertEquals(6, outcome.value.overdueCount)
            assertEquals(5, outcome.value.upcomingTasks.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-001 FR-010 US1 propagates domain error when repository fails`() = runTest {
        repository.forcedError = TaskError.StorageFailure

        useCase(OwnerScope.DeviceLocal, ZoneOffset.UTC).test {
            val outcome = awaitItem()
            assertEquals(AppOutcome.Failure(TaskError.StorageFailure), outcome)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun task(
        id: String,
        status: TaskStatus,
        dueDate: LocalDate?,
    ): Task = Task(
        id = id,
        ownerScope = OwnerScope.DeviceLocal,
        title = "Task $id",
        description = "",
        priority = TaskPriority.MEDIUM,
        status = status,
        dueDate = dueDate,
        createdAt = Instant.parse("2026-12-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T00:00:00Z"),
        deletedAt = null,
        revision = 0L,
    )
}
