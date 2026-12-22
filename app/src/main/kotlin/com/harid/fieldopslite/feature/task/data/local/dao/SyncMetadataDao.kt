package com.harid.fieldopslite.feature.task.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.harid.fieldopslite.feature.task.data.local.entity.SyncMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata WHERE owner_key = :ownerKey LIMIT 1")
    fun observeByOwner(ownerKey: String): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata WHERE owner_key = :ownerKey LIMIT 1")
    suspend fun getByOwner(ownerKey: String): SyncMetadataEntity?

    @Upsert
    suspend fun upsert(entity: SyncMetadataEntity)

    @Query("DELETE FROM sync_metadata WHERE owner_key = :ownerKey")
    suspend fun deleteByOwner(ownerKey: String)
}
