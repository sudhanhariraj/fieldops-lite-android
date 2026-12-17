package com.harid.fieldopslite.feature.task.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import kotlinx.coroutines.flow.Flow

/** Pure Kotlin repository contract for owner-scoped pending outbox intents and sync metadata. */
interface TaskOutboxRepository {
    /** Observes ordered pending changes for [ownerScope]. Always emits emptyList() for DeviceLocal. */
    fun observePendingChanges(ownerScope: OwnerScope): Flow<AppOutcome<List<PendingChange>, TaskError>>

    /** Reads ordered pending changes once for [ownerScope]. Always returns emptyList() for DeviceLocal. */
    suspend fun getPendingChanges(ownerScope: OwnerScope): AppOutcome<List<PendingChange>, TaskError>

    /** Reads per-account sync metadata; returns `null` for DeviceLocal or uninitialized accounts. */
    suspend fun getSyncMetadata(ownerScope: OwnerScope): AppOutcome<SyncMetadata?, TaskError>

    /** Persists per-account sync metadata. */
    suspend fun saveSyncMetadata(metadata: SyncMetadata): AppOutcome<SyncMetadata, TaskError>
}
