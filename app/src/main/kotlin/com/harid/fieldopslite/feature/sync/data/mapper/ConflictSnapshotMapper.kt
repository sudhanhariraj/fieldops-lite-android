package com.harid.fieldopslite.feature.sync.data.mapper

import com.harid.fieldopslite.feature.sync.data.local.entity.ConflictSnapshotEntity
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate

fun ConflictSnapshot.toEntity(): ConflictSnapshotEntity = ConflictSnapshotEntity(
    conflictId = conflictId,
    ownerKey = OwnerScopeMapper.toStorageKey(ownerScope),
    taskId = taskId,
    detectedAtEpochMs = detectedAt.toEpochMilli(),
    localTitle = localTask.title,
    localDescription = localTask.description,
    localPriority = localTask.priority.name,
    localStatus = localTask.status.name,
    localDueDate = localTask.dueDate?.toString(),
    localCreatedAtEpochMs = localTask.createdAt.toEpochMilli(),
    localUpdatedAtEpochMs = localTask.updatedAt.toEpochMilli(),
    localDeletedAtEpochMs = localTask.deletedAt?.toEpochMilli(),
    localRevision = localTask.revision,
    remoteTitle = remoteRecord.task.title,
    remoteDescription = remoteRecord.task.description,
    remotePriority = remoteRecord.task.priority.name,
    remoteStatus = remoteRecord.task.status.name,
    remoteDueDate = remoteRecord.task.dueDate?.toString(),
    remoteCreatedAtEpochMs = remoteRecord.task.createdAt.toEpochMilli(),
    remoteUpdatedAtEpochMs = remoteRecord.task.updatedAt.toEpochMilli(),
    remoteDeletedAtEpochMs = remoteRecord.task.deletedAt?.toEpochMilli(),
    remoteRevision = remoteRecord.task.revision,
    remoteServerUpdatedAtEpochMs = remoteRecord.serverUpdatedAt.toEpochMilli(),
    remoteLastOperationId = remoteRecord.lastOperationId,
)

fun ConflictSnapshotEntity.toDomain(): ConflictSnapshot {
    val accountScope = OwnerScopeMapper.toAccountDomain(ownerKey)
    return ConflictSnapshot(
        conflictId = conflictId,
        ownerScope = accountScope,
        taskId = taskId,
        localTask = Task(
            id = taskId,
            ownerScope = accountScope,
            title = localTitle,
            description = localDescription,
            priority = TaskPriority.valueOf(localPriority),
            status = TaskStatus.valueOf(localStatus),
            dueDate = localDueDate?.let(LocalDate::parse),
            createdAt = Instant.ofEpochMilli(localCreatedAtEpochMs),
            updatedAt = Instant.ofEpochMilli(localUpdatedAtEpochMs),
            deletedAt = localDeletedAtEpochMs?.let(Instant::ofEpochMilli),
            revision = localRevision,
        ),
        remoteRecord = RemoteTaskRecord(
            task = Task(
                id = taskId,
                ownerScope = accountScope,
                title = remoteTitle,
                description = remoteDescription,
                priority = TaskPriority.valueOf(remotePriority),
                status = TaskStatus.valueOf(remoteStatus),
                dueDate = remoteDueDate?.let(LocalDate::parse),
                createdAt = Instant.ofEpochMilli(remoteCreatedAtEpochMs),
                updatedAt = Instant.ofEpochMilli(remoteUpdatedAtEpochMs),
                deletedAt = remoteDeletedAtEpochMs?.let(Instant::ofEpochMilli),
                revision = remoteRevision,
            ),
            serverUpdatedAt = Instant.ofEpochMilli(remoteServerUpdatedAtEpochMs),
            lastOperationId = remoteLastOperationId,
        ),
        detectedAt = Instant.ofEpochMilli(detectedAtEpochMs),
    )
}
