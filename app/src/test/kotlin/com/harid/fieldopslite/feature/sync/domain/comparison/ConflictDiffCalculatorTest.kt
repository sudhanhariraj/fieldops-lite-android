package com.harid.fieldopslite.feature.sync.domain.comparison

import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class ConflictDiffCalculatorTest {
    private val calculator = ConflictDiffCalculator()
    private val account = OwnerScope.Account("uid-1")
    private val created = Instant.parse("2026-12-20T08:00:00Z")
    private val localUpdated = Instant.parse("2026-12-21T09:00:00Z")
    private val remoteUpdated = Instant.parse("2026-12-21T10:00:00Z")

    @Test
    fun `FR-001 US1 compares all five editable fields and surfaces non-overlapping edits explicitly`() {
        val snapshot = ConflictSnapshot(
            conflictId = "c-1",
            ownerScope = account,
            taskId = "t-1",
            localTask = baseTask(
                title = "Inspect meter A",
                description = "Check valves",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 30),
                updatedAt = localUpdated,
                revision = 1L,
            ),
            remoteRecord = RemoteTaskRecord(
                task = baseTask(
                    title = "Inspect meter",
                    description = "Check valves",
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = LocalDate.of(2026, 12, 31),
                    updatedAt = remoteUpdated,
                    revision = 2L,
                ),
                serverUpdatedAt = remoteUpdated,
                lastOperationId = "op-r",
            ),
            detectedAt = remoteUpdated,
        )

        val diff = calculator.calculate(snapshot)

        assertEquals(ConflictDeletionPosture.ACTIVE_BOTH, diff.posture)
        assertEquals(
            setOf(
                ConflictField.TITLE,
                ConflictField.PRIORITY,
                ConflictField.STATUS,
                ConflictField.DUE_DATE,
            ),
            diff.differingFields,
        )
        assertTrue(diff.hasFieldDifferences)
    }

    @Test
    fun `FR-001 US1 detects description difference even when other fields match`() {
        val snapshot = ConflictSnapshot(
            conflictId = "c-2",
            ownerScope = account,
            taskId = "t-2",
            localTask = baseTask(description = "Local note", updatedAt = localUpdated),
            remoteRecord = RemoteTaskRecord(
                task = baseTask(description = "Remote note", updatedAt = remoteUpdated, revision = 2L),
                serverUpdatedAt = remoteUpdated,
                lastOperationId = "op-r",
            ),
            detectedAt = remoteUpdated,
        )

        val diff = calculator.calculate(snapshot)

        assertEquals(ConflictDeletionPosture.ACTIVE_BOTH, diff.posture)
        assertEquals(setOf(ConflictField.DESCRIPTION), diff.differingFields)
    }

    @Test
    fun `FR-001 FR-004 US1 detects remote deletion posture and deletion state diff`() {
        val snapshot = ConflictSnapshot(
            conflictId = "c-3",
            ownerScope = account,
            taskId = "t-3",
            localTask = baseTask(title = "Edited locally", deletedAt = null, updatedAt = localUpdated),
            remoteRecord = RemoteTaskRecord(
                task = baseTask(title = "Inspect meter", deletedAt = remoteUpdated, updatedAt = remoteUpdated, revision = 3L),
                serverUpdatedAt = remoteUpdated,
                lastOperationId = "op-del",
            ),
            detectedAt = remoteUpdated,
        )

        val diff = calculator.calculate(snapshot)

        assertEquals(ConflictDeletionPosture.REMOTE_DELETED, diff.posture)
        assertTrue(ConflictField.DELETION_STATE in diff.differingFields)
        assertTrue(ConflictField.TITLE in diff.differingFields)
    }

    @Test
    fun `FR-001 US1 detects local deletion vs remote edit and both-deleted postures`() {
        val localDeleted = ConflictSnapshot(
            conflictId = "c-4",
            ownerScope = account,
            taskId = "t-4",
            localTask = baseTask(deletedAt = localUpdated, updatedAt = localUpdated),
            remoteRecord = RemoteTaskRecord(
                task = baseTask(deletedAt = null, updatedAt = remoteUpdated, revision = 2L),
                serverUpdatedAt = remoteUpdated,
                lastOperationId = "op-r",
            ),
            detectedAt = remoteUpdated,
        )
        val bothDeleted = localDeleted.copy(
            conflictId = "c-5",
            remoteRecord = localDeleted.remoteRecord.copy(
                task = localDeleted.remoteRecord.task.copy(deletedAt = remoteUpdated),
            ),
        )

        val localDeletedDiff = calculator.calculate(localDeleted)
        val bothDeletedDiff = calculator.calculate(bothDeleted)

        assertEquals(ConflictDeletionPosture.LOCAL_DELETED, localDeletedDiff.posture)
        assertTrue(ConflictField.DELETION_STATE in localDeletedDiff.differingFields)
        assertEquals(ConflictDeletionPosture.BOTH_DELETED, bothDeletedDiff.posture)
        assertEquals(emptySet<ConflictField>(), bothDeletedDiff.differingFields)
    }

    private fun baseTask(
        title: String = "Inspect meter",
        description: String = "Notes",
        priority: TaskPriority = TaskPriority.MEDIUM,
        status: TaskStatus = TaskStatus.TODO,
        dueDate: LocalDate? = LocalDate.of(2026, 12, 30),
        updatedAt: Instant = localUpdated,
        deletedAt: Instant? = null,
        revision: Long = 1L,
    ) = Task(
        id = "t-1",
        ownerScope = account,
        title = title,
        description = description,
        priority = priority,
        status = status,
        dueDate = dueDate,
        createdAt = created,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        revision = revision,
    )
}
