package com.harid.fieldopslite.feature.task.domain.model

import java.time.Instant
import java.time.LocalDate

/** Logical remote synchronization intent recorded for authenticated account mutations. */
enum class PendingOperationType {
    CREATE,
    UPDATE,
    DELETE,
}

/** Lifecycle status of a pending outbox entry. */
enum class PendingChangeStatus {
    PENDING,
    IN_FLIGHT,
    FAILED,
}

/**
 * Durable, ordered outbox operation for [OwnerScope.Account] mutations only.
 * [OwnerScope.DeviceLocal] tasks never produce [PendingChange] records.
 */
data class PendingChange(
    val operationId: String,
    val ownerScope: OwnerScope.Account,
    val taskId: String,
    val operationType: PendingOperationType,
    val baseRevision: Long,
    val sequenceNumber: Long,
    val title: String?,
    val description: String?,
    val priority: TaskPriority?,
    val status: TaskStatus?,
    val dueDate: LocalDate?,
    val deletedAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val attemptCount: Int = 0,
    val syncStatus: PendingChangeStatus = PendingChangeStatus.PENDING,
)
