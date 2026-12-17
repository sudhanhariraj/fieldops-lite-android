package com.harid.fieldopslite.feature.task.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskOutboxRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Hand-written in-memory fake [TaskOutboxRepository] for domain tests. */
class FakeTaskOutboxRepository : TaskOutboxRepository {
    private val changesFlow = MutableStateFlow<List<PendingChange>>(emptyList())
    private val metadataByOwner = mutableMapOf<OwnerScope.Account, SyncMetadata>()

    var forcedError: TaskError? = null

    fun setPendingChanges(changes: List<PendingChange>) {
        changesFlow.value = changes
    }

    override fun observePendingChanges(
        ownerScope: OwnerScope,
    ): Flow<AppOutcome<List<PendingChange>, TaskError>> = changesFlow.map { changes ->
        forcedError?.let { return@map AppOutcome.Failure(it) }
        when (ownerScope) {
            OwnerScope.DeviceLocal -> AppOutcome.Success(emptyList())
            is OwnerScope.Account -> AppOutcome.Success(
                changes
                    .filter { it.ownerScope == ownerScope }
                    .sortedBy { it.sequenceNumber },
            )
        }
    }

    override suspend fun getPendingChanges(
        ownerScope: OwnerScope,
    ): AppOutcome<List<PendingChange>, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        return when (ownerScope) {
            OwnerScope.DeviceLocal -> AppOutcome.Success(emptyList())
            is OwnerScope.Account -> AppOutcome.Success(
                changesFlow.value
                    .filter { it.ownerScope == ownerScope }
                    .sortedBy { it.sequenceNumber },
            )
        }
    }

    override suspend fun getSyncMetadata(
        ownerScope: OwnerScope,
    ): AppOutcome<SyncMetadata?, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        return when (ownerScope) {
            OwnerScope.DeviceLocal -> AppOutcome.Success(null)
            is OwnerScope.Account -> AppOutcome.Success(metadataByOwner[ownerScope])
        }
    }

    override suspend fun saveSyncMetadata(
        metadata: SyncMetadata,
    ): AppOutcome<SyncMetadata, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        metadataByOwner[metadata.ownerScope] = metadata
        return AppOutcome.Success(metadata)
    }
}
