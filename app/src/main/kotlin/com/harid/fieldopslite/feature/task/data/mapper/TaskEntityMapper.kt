package com.harid.fieldopslite.feature.task.data.mapper

import com.harid.fieldopslite.feature.task.data.local.entity.TaskEntity
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    ownerKey = OwnerScopeMapper.toStorageKey(ownerScope),
    title = title,
    description = description,
    priority = priority.name,
    status = status.name,
    dueDate = dueDate?.toString(),
    createdAtEpochMs = createdAt.toEpochMilli(),
    updatedAtEpochMs = updatedAt.toEpochMilli(),
    deletedAtEpochMs = deletedAt?.toEpochMilli(),
    revision = revision,
)

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    ownerScope = OwnerScopeMapper.toDomain(ownerKey),
    title = title,
    description = description,
    priority = TaskPriority.valueOf(priority),
    status = TaskStatus.valueOf(status),
    dueDate = dueDate?.let(LocalDate::parse),
    createdAt = Instant.ofEpochMilli(createdAtEpochMs),
    updatedAt = Instant.ofEpochMilli(updatedAtEpochMs),
    deletedAt = deletedAtEpochMs?.let(Instant::ofEpochMilli),
    revision = revision,
)
