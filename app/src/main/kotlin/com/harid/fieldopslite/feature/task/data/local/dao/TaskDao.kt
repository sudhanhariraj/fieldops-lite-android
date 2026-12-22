package com.harid.fieldopslite.feature.task.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.harid.fieldopslite.feature.task.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE owner_key = :ownerKey AND deleted_at_epoch_ms IS NULL")
    fun observeActiveTasks(ownerKey: String): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE owner_key = :ownerKey AND id = :taskId AND deleted_at_epoch_ms IS NULL LIMIT 1",
    )
    fun observeActiveTaskById(
        ownerKey: String,
        taskId: String,
    ): Flow<TaskEntity?>

    @Query(
        "SELECT * FROM tasks WHERE owner_key = :ownerKey AND id = :taskId AND deleted_at_epoch_ms IS NULL LIMIT 1",
    )
    suspend fun getActiveTaskById(
        ownerKey: String,
        taskId: String,
    ): TaskEntity?

    @Query("SELECT * FROM tasks WHERE owner_key = :ownerKey AND id = :taskId LIMIT 1")
    suspend fun getTaskIncludingDeleted(
        ownerKey: String,
        taskId: String,
    ): TaskEntity?

    @Query("SELECT * FROM tasks WHERE owner_key = :ownerKey")
    suspend fun getAllTasksForOwner(ownerKey: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTask(entity: TaskEntity)

    @Update
    suspend fun updateTask(entity: TaskEntity)

    @Upsert
    suspend fun upsertTask(entity: TaskEntity)

    @Query("DELETE FROM tasks WHERE owner_key = :ownerKey")
    suspend fun deleteAllForOwner(ownerKey: String)
}
