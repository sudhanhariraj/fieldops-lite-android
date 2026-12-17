package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskRawInput
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class CreateTaskUseCaseTest {
    private val repository = FakeTaskRepository()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-17T08:00:00Z"))
    private val idGenerator = FakeIdGenerator("task")
    private val useCase = CreateTaskUseCase(
        taskRepository = repository,
        taskValidator = TaskValidator(),
        timeProvider = timeProvider,
        idGenerator = idGenerator,
    )

    @Test
    fun `FR-001 FR-002 FR-003 FR-004 FR-018 US1 SC-001 creates valid task offline with trimmed fields and revision 0`() = runTest {
        val result = useCase(
            ownerScope = OwnerScope.Account("user-1"),
            draft = TaskDraft(
                title = "  Replace sensor  ",
                description = "  Building C  ",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 22),
            ),
        )

        val expected = Task(
            id = "task-1",
            ownerScope = OwnerScope.Account("user-1"),
            title = "Replace sensor",
            description = "Building C",
            priority = TaskPriority.HIGH,
            status = TaskStatus.TODO,
            dueDate = LocalDate.of(2026, 12, 22),
            createdAt = Instant.parse("2026-12-17T08:00:00Z"),
            updatedAt = Instant.parse("2026-12-17T08:00:00Z"),
            deletedAt = null,
            revision = 0L,
        )

        assertEquals(AppOutcome.Success(expected), result)
        assertEquals(listOf(expected), repository.snapshotAll())
    }

    @Test
    fun `FR-005 US3 SC-004 rejects invalid draft or raw input and leaves repository unchanged`() = runTest {
        val blankTitleResult = useCase(
            ownerScope = OwnerScope.DeviceLocal,
            draft = TaskDraft(title = "   "),
        )
        val invalidRawResult = useCase(
            ownerScope = OwnerScope.DeviceLocal,
            rawInput = TaskRawInput(title = "Valid", priority = "INVALID", status = "TODO"),
        )

        assertEquals(AppOutcome.Failure(TaskError.Validation.BlankTitle), blankTitleResult)
        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidPriority("INVALID")), invalidRawResult)
        assertEquals(emptyList<Task>(), repository.snapshotAll())
    }
}
