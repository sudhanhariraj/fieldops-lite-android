package com.harid.fieldopslite.feature.sync.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Room entity storing complete local and remote snapshots for conflicted tasks (`FR-012`). */
@Entity(
    tableName = "task_conflicts",
    indices = [
        Index(value = ["owner_key", "task_id"], unique = true),
    ],
)
data class ConflictSnapshotEntity(
    @PrimaryKey
    @ColumnInfo(name = "conflict_id")
    val conflictId: String,
    @ColumnInfo(name = "owner_key")
    val ownerKey: String,
    @ColumnInfo(name = "task_id")
    val taskId: String,
    @ColumnInfo(name = "detected_at_epoch_ms")
    val detectedAtEpochMs: Long,
    @ColumnInfo(name = "local_title")
    val localTitle: String,
    @ColumnInfo(name = "local_description")
    val localDescription: String,
    @ColumnInfo(name = "local_priority")
    val localPriority: String,
    @ColumnInfo(name = "local_status")
    val localStatus: String,
    @ColumnInfo(name = "local_due_date")
    val localDueDate: String?,
    @ColumnInfo(name = "local_created_at_epoch_ms")
    val localCreatedAtEpochMs: Long,
    @ColumnInfo(name = "local_updated_at_epoch_ms")
    val localUpdatedAtEpochMs: Long,
    @ColumnInfo(name = "local_deleted_at_epoch_ms")
    val localDeletedAtEpochMs: Long?,
    @ColumnInfo(name = "local_revision")
    val localRevision: Long,
    @ColumnInfo(name = "remote_title")
    val remoteTitle: String,
    @ColumnInfo(name = "remote_description")
    val remoteDescription: String,
    @ColumnInfo(name = "remote_priority")
    val remotePriority: String,
    @ColumnInfo(name = "remote_status")
    val remoteStatus: String,
    @ColumnInfo(name = "remote_due_date")
    val remoteDueDate: String?,
    @ColumnInfo(name = "remote_created_at_epoch_ms")
    val remoteCreatedAtEpochMs: Long,
    @ColumnInfo(name = "remote_updated_at_epoch_ms")
    val remoteUpdatedAtEpochMs: Long,
    @ColumnInfo(name = "remote_deleted_at_epoch_ms")
    val remoteDeletedAtEpochMs: Long?,
    @ColumnInfo(name = "remote_revision")
    val remoteRevision: Long,
    @ColumnInfo(name = "remote_server_updated_at_epoch_ms")
    val remoteServerUpdatedAtEpochMs: Long,
    @ColumnInfo(name = "remote_last_operation_id")
    val remoteLastOperationId: String,
)
