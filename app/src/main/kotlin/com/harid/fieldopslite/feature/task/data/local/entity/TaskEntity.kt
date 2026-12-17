package com.harid.fieldopslite.feature.task.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Room entity storing owner-scoped tasks and deletion tombstones (`FR-001`, `FR-008`, `FR-012`). */
@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["owner_key", "deleted_at_epoch_ms"]),
    ],
)
data class TaskEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "owner_key")
    val ownerKey: String,
    val title: String,
    val description: String,
    val priority: String,
    val status: String,
    @ColumnInfo(name = "due_date")
    val dueDate: String?,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "deleted_at_epoch_ms")
    val deletedAtEpochMs: Long?,
    val revision: Long,
)
