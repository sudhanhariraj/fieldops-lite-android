package com.harid.fieldopslite.feature.task.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Room outbox entity storing deterministic pending changes for authenticated accounts only. */
@Entity(
    tableName = "pending_changes",
    indices = [
        Index(value = ["owner_key", "sequence_number"]),
        Index(value = ["owner_key", "task_id", "sync_status"]),
    ],
)
data class PendingChangeEntity(
    @PrimaryKey
    @ColumnInfo(name = "operation_id")
    val operationId: String,
    @ColumnInfo(name = "owner_key")
    val ownerKey: String,
    @ColumnInfo(name = "task_id")
    val taskId: String,
    @ColumnInfo(name = "operation_type")
    val operationType: String,
    @ColumnInfo(name = "base_revision")
    val baseRevision: Long,
    @ColumnInfo(name = "sequence_number")
    val sequenceNumber: Long,
    val title: String?,
    val description: String?,
    val priority: String?,
    val status: String?,
    @ColumnInfo(name = "due_date")
    val dueDate: String?,
    @ColumnInfo(name = "deleted_at_epoch_ms")
    val deletedAtEpochMs: Long?,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "attempt_count")
    val attemptCount: Int,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String,
)
