package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class DeleteTaskUseCaseTest {
    private val repository = FakeTaskRepository()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-17T08:00:00Z"))
    private val useCase = DeleteTaskUseCase(repository, TaskValidator(), timeProvider)

    @Test
    fun `FR-004 FR-008 US1 deletes task with deletedAt tombstone and rejects second delete`() = runTest {
        val task = Task(
            id = "task-1",
            ownerScope = OwnerScope.Account("user-1"),
            title = "Close ticket",
            description = "",
            priority = TaskPriority.LOW,
            status = TaskStatus.TODO,
            dueDate = null,
            createdAt = Instant.parse("2026-12-17T08:00:00Z"),
            updatedAt = Instant.parse("2026-12-17T08:00:00Z"),
            deletedAt = null,
            revision = 2L,
        )
        repository.seed(task)
        val deletedAt = timeProvider.advanceBySeconds(90)

        val firstDelete = useCase(OwnerScope.Account("user-1"), "task-1")
        val secondDelete = useCase(OwnerScope.Account("user-1"), "task-1")

        assertEquals(AppOutcome.Success(Unit), firstDelete)
        assertEquals(AppOutcome.Failure(TaskError.NotFound("task-1")), secondDelete)
        assertEquals(
            listOf(task.copy(updatedAt = deletedAt, deletedAt = deletedAt)),
            repository.snapshotAll(),
        )
    }
}
