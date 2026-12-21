package com.harid.fieldopslite.feature.task.data.datasource

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class OutboxReconcilerTest {
    private val reconciler = OutboxReconciler()
    private val account = OwnerScope.Account("user-a")
    private val t0 = Instant.parse("2026-12-17T08:00:00Z")
    private val t1 = Instant.parse("2026-12-17T08:01:00Z")
    private val t2 = Instant.parse("2026-12-17T08:02:00Z")

    private fun sampleTask(
        ownerScope: OwnerScope = account,
        revision: Long = 0L,
        title: String = "Valve check",
    ) = Task(
        id = "task-1",
        ownerScope = ownerScope,
        title = title,
        description = "Line 2",
        priority = TaskPriority.MEDIUM,
        status = TaskStatus.TODO,
        dueDate = LocalDate.of(2026, 12, 21),
        createdAt = t0,
        updatedAt = t0,
        deletedAt = null,
        revision = revision,
    )

    @Test
    fun `FR-014 US4 DeviceLocal mutations always produce NoOp outbox actions`() {
        val localTask = sampleTask(ownerScope = OwnerScope.DeviceLocal)

        assertEquals(
            OutboxAction.NoOp,
            reconciler.reconcileOnCreate(localTask, operationId = "op-1", nextSequenceNumber = 1L),
        )
        assertEquals(
            OutboxAction.NoOp,
            reconciler.reconcileOnUpdate(
                ownerScope = OwnerScope.DeviceLocal,
                updatedTask = localTask.copy(updatedAt = t1),
                existingPending = null,
                operationId = "op-2",
                nextSequenceNumber = 2L,
                now = t1,
            ),
        )
        assertEquals(
            OutboxAction.NoOp,
            reconciler.reconcileOnDelete(
                ownerScope = OwnerScope.DeviceLocal,
                deletedTask = localTask.copy(updatedAt = t2, deletedAt = t2),
                existingPending = null,
                operationId = "op-3",
                nextSequenceNumber = 3L,
                deletedAt = t2,
            ),
        )
    }

    @Test
    fun `FR-009 FR-010 SC-003 coalesces CREATE plus UPDATE into single CREATE preserving operationId and sequence`() {
        val created = sampleTask(revision = 0L)
        val createAction = reconciler.reconcileOnCreate(created, operationId = "op-create", nextSequenceNumber = 10L)
            as OutboxAction.Upsert

        val updated = created.copy(title = "Valve check updated", status = TaskStatus.IN_PROGRESS, updatedAt = t1)
        val updateAction = reconciler.reconcileOnUpdate(
            ownerScope = account,
            updatedTask = updated,
            existingPending = createAction.pendingChange,
            operationId = "op-ignored",
            nextSequenceNumber = 11L,
            now = t1,
        ) as OutboxAction.Upsert

        assertEquals(PendingOperationType.CREATE, updateAction.pendingChange.operationType)
        assertEquals("op-create", updateAction.pendingChange.operationId)
        assertEquals(10L, updateAction.pendingChange.sequenceNumber)
        assertEquals(0L, updateAction.pendingChange.baseRevision)
        assertEquals("Valve check updated", updateAction.pendingChange.title)
        assertEquals(TaskStatus.IN_PROGRESS, updateAction.pendingChange.status)
        assertEquals(t1, updateAction.pendingChange.updatedAt)
    }

    @Test
    fun `FR-010 SC-003 deleting an unsent CREATE cancels pending CREATE`() {
        val unsentCreate = PendingChange(
            operationId = "op-create",
            ownerScope = account,
            taskId = "task-1",
            operationType = PendingOperationType.CREATE,
            baseRevision = 0L,
            sequenceNumber = 1L,
            title = "Draft",
            description = "",
            priority = TaskPriority.LOW,
            status = TaskStatus.TODO,
            dueDate = null,
            deletedAt = null,
            createdAt = t0,
            updatedAt = t0,
            syncStatus = PendingChangeStatus.PENDING,
        )

        val action = reconciler.reconcileOnDelete(
            ownerScope = account,
            deletedTask = sampleTask(revision = 0L).copy(updatedAt = t1, deletedAt = t1),
            existingPending = unsentCreate,
            operationId = "op-delete",
            nextSequenceNumber = 2L,
            deletedAt = t1,
        )

        assertEquals(OutboxAction.DeleteByOperationId("op-create"), action)
    }

    @Test
    fun `FR-008 FR-010 SC-003 coalesces UPDATE plus UPDATE and supersedes UPDATE with DELETE`() {
        val syncedTask = sampleTask(revision = 4L)
        val firstUpdate = reconciler.reconcileOnUpdate(
            ownerScope = account,
            updatedTask = syncedTask.copy(title = "Edit 1", updatedAt = t1),
            existingPending = null,
            operationId = "op-update",
            nextSequenceNumber = 5L,
            now = t1,
        ) as OutboxAction.Upsert

        val secondUpdate = reconciler.reconcileOnUpdate(
            ownerScope = account,
            updatedTask = syncedTask.copy(title = "Edit 2", updatedAt = t2),
            existingPending = firstUpdate.pendingChange,
            operationId = "op-update-2",
            nextSequenceNumber = 6L,
            now = t2,
        ) as OutboxAction.Upsert

        assertEquals(PendingOperationType.UPDATE, secondUpdate.pendingChange.operationType)
        assertEquals("op-update", secondUpdate.pendingChange.operationId)
        assertEquals(4L, secondUpdate.pendingChange.baseRevision)
        assertEquals("Edit 2", secondUpdate.pendingChange.title)

        val deleteAction = reconciler.reconcileOnDelete(
            ownerScope = account,
            deletedTask = syncedTask.copy(updatedAt = t2, deletedAt = t2),
            existingPending = secondUpdate.pendingChange,
            operationId = "op-delete",
            nextSequenceNumber = 7L,
            deletedAt = t2,
        ) as OutboxAction.Upsert

        assertEquals(PendingOperationType.DELETE, deleteAction.pendingChange.operationType)
        assertEquals("op-update", deleteAction.pendingChange.operationId)
        assertEquals(4L, deleteAction.pendingChange.baseRevision)
        assertEquals(t2, deleteAction.pendingChange.deletedAt)
        assertEquals(null, deleteAction.pendingChange.title)
    }

    @Test
    fun `FR-007 US3 editing or deleting after FAILED mutation supersedes failed op cleanly without duplicates`() {
        val failedUpdate = PendingChange(
            operationId = "op-failed-upd",
            ownerScope = account,
            taskId = "task-1",
            operationType = PendingOperationType.UPDATE,
            baseRevision = 4L,
            sequenceNumber = 5L,
            title = "Failed edit",
            description = "Line 2",
            priority = TaskPriority.MEDIUM,
            status = TaskStatus.TODO,
            dueDate = null,
            deletedAt = null,
            createdAt = t0,
            updatedAt = t1,
            attemptCount = 3,
            syncStatus = PendingChangeStatus.FAILED,
        )

        val editedAfterFailure = reconciler.reconcileOnUpdate(
            ownerScope = account,
            updatedTask = sampleTask(revision = 4L, title = "Retried edit").copy(updatedAt = t2),
            existingPending = failedUpdate,
            operationId = "op-new-upd",
            nextSequenceNumber = 8L,
            now = t2,
        ) as OutboxAction.Upsert

        assertEquals("op-failed-upd", editedAfterFailure.pendingChange.operationId)
        assertEquals(PendingOperationType.UPDATE, editedAfterFailure.pendingChange.operationType)
        assertEquals(PendingChangeStatus.PENDING, editedAfterFailure.pendingChange.syncStatus)
        assertEquals(0, editedAfterFailure.pendingChange.attemptCount)
        assertEquals("Retried edit", editedAfterFailure.pendingChange.title)

        val deletedAfterFailure = reconciler.reconcileOnDelete(
            ownerScope = account,
            deletedTask = sampleTask(revision = 4L).copy(updatedAt = t2, deletedAt = t2),
            existingPending = failedUpdate,
            operationId = "op-new-del",
            nextSequenceNumber = 9L,
            deletedAt = t2,
        ) as OutboxAction.Upsert

        assertEquals(PendingOperationType.DELETE, deletedAfterFailure.pendingChange.operationType)
        assertEquals(PendingChangeStatus.PENDING, deletedAfterFailure.pendingChange.syncStatus)
        assertEquals(0, deletedAfterFailure.pendingChange.attemptCount)
        assertEquals(4L, deletedAfterFailure.pendingChange.baseRevision)

        val failedCreate = failedUpdate.copy(
            operationId = "op-failed-create",
            operationType = PendingOperationType.CREATE,
            baseRevision = 0L,
        )
        assertEquals(
            OutboxAction.DeleteByOperationId("op-failed-create"),
            reconciler.reconcileOnDelete(
                ownerScope = account,
                deletedTask = sampleTask(revision = 0L).copy(updatedAt = t2, deletedAt = t2),
                existingPending = failedCreate,
                operationId = "op-del-create",
                nextSequenceNumber = 10L,
                deletedAt = t2,
            ),
        )
    }
}
