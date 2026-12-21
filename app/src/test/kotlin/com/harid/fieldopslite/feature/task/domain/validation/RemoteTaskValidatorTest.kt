package com.harid.fieldopslite.feature.task.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class RemoteTaskValidatorTest {
    private val validator = RemoteTaskValidator(TaskValidator())

    @Test
    fun `FR-001 FR-005 FR-014 US1 validates and trims valid create request`() {
        val t0 = Instant.parse("2026-12-21T10:00:00Z")
        val request = RemoteCreateTaskRequest(
            ownerId = "  uid-123  ",
            taskId = "  task-1  ",
            operationId = "  op-1  ",
            draft = TaskDraft(
                title = "  Inspect pump  ",
                description = "  Check pressure gauge  ",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 25),
            ),
            clientCreatedAt = t0,
            clientUpdatedAt = t0,
        )

        val result = validator.validateCreateRequest(request)
        assertTrue(result is AppOutcome.Success<*>)
        val validated = (result as AppOutcome.Success).value
        assertEquals("uid-123", validated.ownerId)
        assertEquals("task-1", validated.taskId)
        assertEquals("op-1", validated.operationId)
        assertEquals("Inspect pump", validated.draft.title)
        assertEquals("Check pressure gauge", validated.draft.description)
    }

    @Test
    fun `FR-001 FR-014 rejects blank or path-unsafe ownerId, taskId, and operationId`() {
        assertTrue(validator.validateOwnerId(" ").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateOwnerId("user/other").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateTaskId("").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateTaskId("a/b").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateTaskId("..").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateOperationId(" ").errorOrNull() is RemoteTaskError.ValidationFailed)
        assertTrue(validator.validateOperationId("x".repeat(129)).errorOrNull() is RemoteTaskError.ValidationFailed)
    }

    @Test
    fun `FR-004 FR-005 US2 rejects non-positive expectedRevision on update and delete`() {
        val t1 = Instant.parse("2026-12-21T10:05:00Z")
        val invalidUpdate = RemoteUpdateTaskRequest(
            ownerId = "uid-1",
            taskId = "task-1",
            operationId = "op-2",
            expectedRevision = 0L,
            draft = TaskDraft(title = "Valid title"),
            clientUpdatedAt = t1,
        )
        val invalidDelete = RemoteDeleteTaskRequest(
            ownerId = "uid-1",
            taskId = "task-1",
            operationId = "op-3",
            expectedRevision = -1L,
            deletedAt = t1,
        )

        assertTrue(validator.validateUpdateRequest(invalidUpdate) is AppOutcome.Failure<*>)
        assertTrue(validator.validateDeleteRequest(invalidDelete) is AppOutcome.Failure<*>)
    }

    @Test
    fun `FR-002 rejects invalid page size and clientUpdatedAt earlier than clientCreatedAt`() {
        val t1 = Instant.parse("2026-12-21T10:05:00Z")
        val t0 = Instant.parse("2026-12-21T10:00:00Z")
        val badTimeCreate = RemoteCreateTaskRequest(
            ownerId = "uid-1",
            taskId = "task-1",
            operationId = "op-1",
            draft = TaskDraft(title = "Task"),
            clientCreatedAt = t1,
            clientUpdatedAt = t0,
        )

        assertTrue(validator.validateCreateRequest(badTimeCreate) is AppOutcome.Failure<*>)
        assertTrue(validator.validatePageSize(0) is AppOutcome.Failure<*>)
        assertTrue(validator.validatePageSize(501) is AppOutcome.Failure<*>)
        assertTrue(validator.validatePageSize(100) is AppOutcome.Success<*>)
    }

    private fun <T, E> AppOutcome<T, E>.errorOrNull(): E? = (this as? AppOutcome.Failure)?.error
}
