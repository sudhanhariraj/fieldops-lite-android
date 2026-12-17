package com.harid.fieldopslite.feature.task.data.mapper

import android.database.sqlite.SQLiteException
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.CancellationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class TaskMappersAndErrorMapperTest {
    @Test
    fun `FR-012 FR-013 OwnerScopeMapper prevents collision between DeviceLocal and Account`() {
        val localKey = OwnerScopeMapper.toStorageKey(OwnerScope.DeviceLocal)
        val sneakyAccountKey = OwnerScopeMapper.toStorageKey(OwnerScope.Account("local:device"))

        assertNotEquals(localKey, sneakyAccountKey)
        assertEquals(OwnerScope.DeviceLocal, OwnerScopeMapper.toDomain(localKey))
        assertEquals(OwnerScope.Account("local:device"), OwnerScopeMapper.toDomain(sneakyAccountKey))
    }

    @Test
    fun `FR-001 FR-018 TaskEntityMapper preserves calendar LocalDate and UTC Instant round-trip`() {
        val task = Task(
            id = "task-42",
            ownerScope = OwnerScope.Account("user-a"),
            title = "Calibrate meter",
            description = "Site B",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = LocalDate.of(2026, 3, 8), // US DST spring-forward date
            createdAt = Instant.parse("2026-03-01T08:15:30.123Z"),
            updatedAt = Instant.parse("2026-03-02T09:00:00Z"),
            deletedAt = null,
            revision = 3L,
        )

        val entity = task.toEntity()
        val roundTripped = entity.toDomain()

        assertEquals("2026-03-08", entity.dueDate)
        assertEquals(task, roundTripped)
    }

    @Test
    fun `FR-009 SyncMetadata and PendingChange mappers round-trip cleanly`() {
        val change = PendingChange(
            operationId = "op-1",
            ownerScope = OwnerScope.Account("user-a"),
            taskId = "task-1",
            operationType = PendingOperationType.UPDATE,
            baseRevision = 2L,
            sequenceNumber = 7L,
            title = "Updated",
            description = "Details",
            priority = TaskPriority.MEDIUM,
            status = TaskStatus.COMPLETED,
            dueDate = LocalDate.of(2026, 12, 30),
            deletedAt = null,
            createdAt = Instant.parse("2026-12-17T00:00:00Z"),
            updatedAt = Instant.parse("2026-12-17T01:00:00Z"),
            attemptCount = 1,
            syncStatus = PendingChangeStatus.PENDING,
        )
        val metadata = SyncMetadata(
            ownerScope = OwnerScope.Account("user-a"),
            lastSuccessfulSyncAt = Instant.parse("2026-12-16T23:59:59Z"),
            remoteCursor = "cursor-99",
            updatedAt = Instant.parse("2026-12-17T00:00:00Z"),
        )

        assertEquals(change, change.toEntity().toDomain())
        assertEquals(metadata, metadata.toEntity().toDomain())
    }

    @Test
    fun `FR-011 US3 PersistenceErrorMapper maps SQLiteException to StorageFailure and rethrows CancellationException`() {
        val mappedSqlite = PersistenceErrorMapper.map(SQLiteException("disk I/O error"))
        val mappedIllegalState = PersistenceErrorMapper.map(IllegalStateException("db closed"))

        assertEquals(TaskError.StorageFailure, mappedSqlite)
        assertEquals(TaskError.StorageFailure, mappedIllegalState)
        assertThrows(CancellationException::class.java) {
            PersistenceErrorMapper.map(CancellationException("cancelled"))
        }
    }
}
