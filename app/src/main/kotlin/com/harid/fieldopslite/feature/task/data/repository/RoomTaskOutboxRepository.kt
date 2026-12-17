package com.harid.fieldopslite.feature.task.data.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.data.datasource.TaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.mapper.PersistenceErrorMapper
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskOutboxRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Local [TaskOutboxRepository] strictly isolating account outbox and sync metadata. */
class RoomTaskOutboxRepository
@Inject
constructor(
    private val localDataSource: TaskLocalDataSource,
) : TaskOutboxRepository {
    override fun observePendingChanges(
        ownerScope: OwnerScope,
    ): Flow<AppOutcome<List<PendingChange>, TaskError>> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(AppOutcome.Success(emptyList()))
        }
        return localDataSource.observePendingChanges(ownerScope)
            .map<List<PendingChange>, AppOutcome<List<PendingChange>, TaskError>> {
                AppOutcome.Success(it)
            }
            .catch { throwable ->
                emit(AppOutcome.Failure(PersistenceErrorMapper.map(throwable)))
            }
    }

    override suspend fun getPendingChanges(
        ownerScope: OwnerScope,
    ): AppOutcome<List<PendingChange>, TaskError> = try {
        if (ownerScope !is OwnerScope.Account) {
            AppOutcome.Success(emptyList())
        } else {
            AppOutcome.Success(localDataSource.getPendingChanges(ownerScope))
        }
    } catch (throwable: Throwable) {
        AppOutcome.Failure(PersistenceErrorMapper.map(throwable))
    }

    override suspend fun getSyncMetadata(
        ownerScope: OwnerScope,
    ): AppOutcome<SyncMetadata?, TaskError> = try {
        when (ownerScope) {
            OwnerScope.DeviceLocal -> AppOutcome.Success(null)
            is OwnerScope.Account -> AppOutcome.Success(localDataSource.getSyncMetadata(ownerScope))
        }
    } catch (throwable: Throwable) {
        AppOutcome.Failure(PersistenceErrorMapper.map(throwable))
    }

    override suspend fun saveSyncMetadata(
        metadata: SyncMetadata,
    ): AppOutcome<SyncMetadata, TaskError> = try {
        AppOutcome.Success(localDataSource.saveSyncMetadata(metadata))
    } catch (throwable: Throwable) {
        AppOutcome.Failure(PersistenceErrorMapper.map(throwable))
    }
}
