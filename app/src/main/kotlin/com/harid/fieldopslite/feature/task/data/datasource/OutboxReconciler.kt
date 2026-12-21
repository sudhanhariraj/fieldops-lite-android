package com.harid.fieldopslite.feature.task.data.datasource

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.Task
import java.time.Instant
import javax.inject.Inject

/** Resulting outbox mutation produced by [OutboxReconciler]. */
sealed interface OutboxAction {
    data object NoOp : OutboxAction

    data class Upsert(val pendingChange: PendingChange) : OutboxAction

    data class DeleteByOperationId(val operationId: String) : OutboxAction
}

/**
 * Deterministic outbox coalescing rules (`FR-009`, `FR-010`, `FR-014`).
 * Never generates outbox operations for [OwnerScope.DeviceLocal].
 */
class OutboxReconciler
@Inject
constructor() {
    fun reconcileOnCreate(
        task: Task,
        operationId: String,
        nextSequenceNumber: Long,
    ): OutboxAction {
        val account = task.ownerScope as? OwnerScope.Account ?: return OutboxAction.NoOp
        return OutboxAction.Upsert(
            PendingChange(
                operationId = operationId,
                ownerScope = account,
                taskId = task.id,
                operationType = PendingOperationType.CREATE,
                baseRevision = task.revision,
                sequenceNumber = nextSequenceNumber,
                title = task.title,
                description = task.description,
                priority = task.priority,
                status = task.status,
                dueDate = task.dueDate,
                deletedAt = null,
                createdAt = task.createdAt,
                updatedAt = task.updatedAt,
            ),
        )
    }

    fun reconcileOnUpdate(
        ownerScope: OwnerScope,
        updatedTask: Task,
        existingPending: PendingChange?,
        operationId: String,
        nextSequenceNumber: Long,
        now: Instant,
    ): OutboxAction {
        val account = ownerScope as? OwnerScope.Account ?: return OutboxAction.NoOp
        if (existingPending != null &&
            (
                existingPending.syncStatus == PendingChangeStatus.PENDING ||
                    existingPending.syncStatus == PendingChangeStatus.FAILED
                )
        ) {
            return OutboxAction.Upsert(
                existingPending.copy(
                    title = updatedTask.title,
                    description = updatedTask.description,
                    priority = updatedTask.priority,
                    status = updatedTask.status,
                    dueDate = updatedTask.dueDate,
                    updatedAt = now,
                    attemptCount = 0,
                    syncStatus = PendingChangeStatus.PENDING,
                ),
            )
        }
        return OutboxAction.Upsert(
            PendingChange(
                operationId = operationId,
                ownerScope = account,
                taskId = updatedTask.id,
                operationType = PendingOperationType.UPDATE,
                baseRevision = updatedTask.revision,
                sequenceNumber = nextSequenceNumber,
                title = updatedTask.title,
                description = updatedTask.description,
                priority = updatedTask.priority,
                status = updatedTask.status,
                dueDate = updatedTask.dueDate,
                deletedAt = null,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    fun reconcileOnDelete(
        ownerScope: OwnerScope,
        deletedTask: Task,
        existingPending: PendingChange?,
        operationId: String,
        nextSequenceNumber: Long,
        deletedAt: Instant,
    ): OutboxAction {
        val account = ownerScope as? OwnerScope.Account ?: return OutboxAction.NoOp
        if (existingPending != null &&
            (
                existingPending.syncStatus == PendingChangeStatus.PENDING ||
                    existingPending.syncStatus == PendingChangeStatus.FAILED
                )
        ) {
            if (existingPending.operationType == PendingOperationType.CREATE) {
                return OutboxAction.DeleteByOperationId(existingPending.operationId)
            }
            return OutboxAction.Upsert(
                existingPending.copy(
                    operationType = PendingOperationType.DELETE,
                    title = null,
                    description = null,
                    priority = null,
                    status = null,
                    dueDate = null,
                    deletedAt = deletedAt,
                    updatedAt = deletedAt,
                    attemptCount = 0,
                    syncStatus = PendingChangeStatus.PENDING,
                ),
            )
        }
        return OutboxAction.Upsert(
            PendingChange(
                operationId = operationId,
                ownerScope = account,
                taskId = deletedTask.id,
                operationType = PendingOperationType.DELETE,
                baseRevision = deletedTask.revision,
                sequenceNumber = nextSequenceNumber,
                title = null,
                description = null,
                priority = null,
                status = null,
                dueDate = null,
                deletedAt = deletedAt,
                createdAt = deletedAt,
                updatedAt = deletedAt,
            ),
        )
    }
}
