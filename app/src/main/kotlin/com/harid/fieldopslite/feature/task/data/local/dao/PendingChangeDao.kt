package com.harid.fieldopslite.feature.task.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.harid.fieldopslite.feature.task.data.local.entity.PendingChangeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingChangeDao {
    @Query("SELECT * FROM pending_changes WHERE owner_key = :ownerKey ORDER BY sequence_number ASC")
    fun observeByOwner(ownerKey: String): Flow<List<PendingChangeEntity>>

    @Query("SELECT * FROM pending_changes WHERE owner_key = :ownerKey ORDER BY sequence_number ASC")
    suspend fun getByOwner(ownerKey: String): List<PendingChangeEntity>

    @Query(
        """
        SELECT * FROM pending_changes
        WHERE owner_key = :ownerKey AND task_id = :taskId AND sync_status = :syncStatus
        LIMIT 1
        """,
    )
    suspend fun findByTaskAndStatus(
        ownerKey: String,
        taskId: String,
        syncStatus: String,
    ): PendingChangeEntity?

    @Query(
        """
        SELECT * FROM pending_changes
        WHERE owner_key = :ownerKey AND task_id = :taskId
        ORDER BY sequence_number DESC
        LIMIT 1
        """,
    )
    suspend fun findAnyForTask(
        ownerKey: String,
        taskId: String,
    ): PendingChangeEntity?

    @Query("SELECT COALESCE(MAX(sequence_number), 0) FROM pending_changes")
    suspend fun getMaxSequenceNumber(): Long

    @Upsert
    suspend fun upsert(entity: PendingChangeEntity)

    @Query(
        """
        UPDATE pending_changes
        SET sync_status = :syncStatus, attempt_count = :attemptCount, updated_at_epoch_ms = :updatedAtEpochMs
        WHERE operation_id = :operationId
        """,
    )
    suspend fun updateStatusAndAttempts(
        operationId: String,
        syncStatus: String,
        attemptCount: Int,
        updatedAtEpochMs: Long,
    )

    @Query("DELETE FROM pending_changes WHERE operation_id = :operationId")
    suspend fun deleteByOperationId(operationId: String)

    @Query("DELETE FROM pending_changes WHERE owner_key = :ownerKey")
    suspend fun deleteAllForOwner(ownerKey: String)
}
