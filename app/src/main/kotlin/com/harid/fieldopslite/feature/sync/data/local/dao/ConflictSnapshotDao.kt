package com.harid.fieldopslite.feature.sync.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.harid.fieldopslite.feature.sync.data.local.entity.ConflictSnapshotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConflictSnapshotDao {
    @Query("SELECT * FROM task_conflicts WHERE owner_key = :ownerKey ORDER BY detected_at_epoch_ms DESC")
    fun observeByOwner(ownerKey: String): Flow<List<ConflictSnapshotEntity>>

    @Query("SELECT * FROM task_conflicts WHERE owner_key = :ownerKey AND task_id = :taskId LIMIT 1")
    fun observeByOwnerAndTask(
        ownerKey: String,
        taskId: String,
    ): Flow<ConflictSnapshotEntity?>

    @Query("SELECT * FROM task_conflicts WHERE owner_key = :ownerKey AND task_id = :taskId LIMIT 1")
    suspend fun getByOwnerAndTask(
        ownerKey: String,
        taskId: String,
    ): ConflictSnapshotEntity?

    @Upsert
    suspend fun upsert(entity: ConflictSnapshotEntity)

    @Query("DELETE FROM task_conflicts WHERE owner_key = :ownerKey AND task_id = :taskId")
    suspend fun deleteByOwnerAndTask(
        ownerKey: String,
        taskId: String,
    )

    @Query("DELETE FROM task_conflicts WHERE owner_key = :ownerKey")
    suspend fun deleteAllForOwner(ownerKey: String)
}
