package com.harid.fieldopslite.feature.task.data.mapper

import com.harid.fieldopslite.feature.task.data.local.entity.PendingChangeEntity
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate

fun PendingChange.toEntity(): PendingChangeEntity = PendingChangeEntity(
    operationId = operationId,
    ownerKey = OwnerScopeMapper.toStorageKey(ownerScope),
    taskId = taskId,
    operationType = operationType.name,
    baseRevision = baseRevision,
    sequenceNumber = sequenceNumber,
    title = title,
    description = description,
    priority = priority?.name,
    status = status?.name,
    dueDate = dueDate?.toString(),
    deletedAtEpochMs = deletedAt?.toEpochMilli(),
    createdAtEpochMs = createdAt.toEpochMilli(),
    updatedAtEpochMs = updatedAt.toEpochMilli(),
    attemptCount = attemptCount,
    syncStatus = syncStatus.name,
)

fun PendingChangeEntity.toDomain(): PendingChange = PendingChange(
    operationId = operationId,
    ownerScope = OwnerScopeMapper.toAccountDomain(ownerKey),
    taskId = taskId,
    operationType = PendingOperationType.valueOf(operationType),
    baseRevision = baseRevision,
    sequenceNumber = sequenceNumber,
    title = title,
    description = description,
    priority = priority?.let(TaskPriority::valueOf),
    status = status?.let(TaskStatus::valueOf),
    dueDate = dueDate?.let(LocalDate::parse),
    deletedAt = deletedAtEpochMs?.let(Instant::ofEpochMilli),
    createdAt = Instant.ofEpochMilli(createdAtEpochMs),
    updatedAt = Instant.ofEpochMilli(updatedAtEpochMs),
    attemptCount = attemptCount,
    syncStatus = PendingChangeStatus.valueOf(syncStatus),
)
