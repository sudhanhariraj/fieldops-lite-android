package com.harid.fieldopslite.feature.task.data.remote

import com.google.firebase.Timestamp
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class RemoteTaskDtoMapperTest {
    private val mapper = RemoteTaskDtoMapper(TaskValidator())

    @Test
    fun `FR-003 FR-008 FR-012 SC-004 maps valid active and tombstone DTOs to RemoteTaskRecord`() {
        val created = Instant.parse("2026-12-20T09:00:00Z")
        val updated = Instant.parse("2026-12-21T10:00:00Z")
        val deleted = Instant.parse("2026-12-21T11:00:00Z")
        val serverUpdated = Instant.parse("2026-12-21T11:00:05.123456Z")

        val dto = RemoteTaskDto(
            id = "task-1",
            ownerId = "uid-1",
            title = "Replace filter",
            description = "Use part B2",
            priority = "HIGH",
            status = "IN_PROGRESS",
            dueDate = "2026-12-30",
            createdAt = Timestamp(created.epochSecond, created.nano),
            updatedAt = Timestamp(updated.epochSecond, updated.nano),
            deletedAt = Timestamp(deleted.epochSecond, deleted.nano),
            revision = 3L,
            serverUpdatedAt = Timestamp(serverUpdated.epochSecond, serverUpdated.nano),
            lastOperationId = "op-3",
        )

        val result = mapper.toDomain(dto, expectedDocumentId = "task-1", expectedOwnerId = "uid-1")
        assertTrue(result is AppOutcome.Success<*>)
        val record = (result as AppOutcome.Success).value
        assertEquals(OwnerScope.Account("uid-1"), record.task.ownerScope)
        assertEquals("Replace filter", record.task.title)
        assertEquals(TaskPriority.HIGH, record.task.priority)
        assertEquals(TaskStatus.IN_PROGRESS, record.task.status)
        assertEquals(LocalDate.of(2026, 12, 30), record.task.dueDate)
        assertEquals(deleted, record.task.deletedAt)
        assertEquals(3L, record.task.revision)
        assertEquals(serverUpdated, record.serverUpdatedAt)
        assertEquals("op-3", record.lastOperationId)
    }

    @Test
    fun `FR-003 FR-008 rejects malformed, cross-owner, missing-field, or zero-revision DTOs`() {
        val ts = Timestamp(1_797_936_000L, 0)
        val validBase = RemoteTaskDto(
            id = "task-1",
            ownerId = "uid-1",
            title = "Check pump",
            description = "",
            priority = "MEDIUM",
            status = "TODO",
            dueDate = null,
            createdAt = ts,
            updatedAt = ts,
            deletedAt = null,
            revision = 1L,
            serverUpdatedAt = ts,
            lastOperationId = "op-1",
        )

        val invalidDtos = listOf(
            validBase.copy(ownerId = "uid-other"),
            validBase.copy(id = "task-other"),
            validBase.copy(title = " "),
            validBase.copy(priority = "URGENT"),
            validBase.copy(status = "ARCHIVED"),
            validBase.copy(dueDate = "2026-02-31"),
            validBase.copy(revision = 0L),
            validBase.copy(serverUpdatedAt = null),
            validBase.copy(lastOperationId = null),
        )

        invalidDtos.forEach { badDto ->
            val outcome = mapper.toDomain(badDto, expectedDocumentId = "task-1", expectedOwnerId = "uid-1")
            assertEquals(AppOutcome.Failure(RemoteTaskError.InvalidRemoteData("task-1")), outcome)
        }
        assertNull(validBase.dueDate)
    }
}
