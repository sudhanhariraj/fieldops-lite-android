package com.harid.fieldopslite.feature.task.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Room entity storing per-account synchronization metadata across restarts. */
@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "owner_key")
    val ownerKey: String,
    @ColumnInfo(name = "last_successful_sync_epoch_ms")
    val lastSuccessfulSyncEpochMs: Long?,
    @ColumnInfo(name = "remote_cursor")
    val remoteCursor: String?,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "last_sync_status", defaultValue = "IDLE")
    val lastSyncStatus: String = "IDLE",
    @ColumnInfo(name = "last_sync_error")
    val lastSyncError: String? = null,
)
