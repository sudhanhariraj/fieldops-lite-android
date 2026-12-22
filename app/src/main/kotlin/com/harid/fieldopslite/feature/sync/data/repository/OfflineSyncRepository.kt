package com.harid.fieldopslite.feature.sync.data.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.sync.data.engine.TaskSyncEngine
import com.harid.fieldopslite.feature.sync.data.local.SyncLocalStore
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataSnapshot
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataStatus
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.repository.SyncScheduleTrigger
import com.harid.fieldopslite.feature.task.domain.repository.TaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reactive [SyncRepository] combining live Room outbox/conflict/metadata streams with
 * single-flight [TaskSyncEngine] execution and WorkManager scheduling.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OfflineSyncRepository
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val outboxRepository: TaskOutboxRepository,
    private val remoteRepository: TaskRemoteRepository,
    private val localStore: SyncLocalStore,
    private val syncEngine: TaskSyncEngine,
    private val scheduleTrigger: SyncScheduleTrigger,
) : SyncRepository {
    override fun observeSyncSummary(): Flow<SyncStateSummary> = authRepository.observeSession()
        .flatMapLatest { session ->
            when (session) {
                is AuthSession.Authenticated -> {
                    val scope = OwnerScope.Account(session.account.userId)
                    combine(
                        outboxRepository.observePendingChanges(scope),
                        localStore.observeConflicts(scope),
                        localStore.observeSyncMetadata(scope),
                        syncEngine.isSyncing,
                    ) { pendingOutcome, conflicts, metadataSnap, isSyncing ->
                        val pendingList = (pendingOutcome as? AppOutcome.Success<List<PendingChange>>)?.value.orEmpty()
                        buildAuthenticatedSummary(
                            scope = scope,
                            pendingCount = pendingList.size,
                            conflictedCount = conflicts.size,
                            metadataSnap = metadataSnap,
                            isSyncing = isSyncing,
                        )
                    }
                }

                is AuthSession.SessionExpired -> flowOf(
                    SyncStateSummary(
                        ownerScope = OwnerScope.DeviceLocal,
                        status = SyncStatus.FAILED,
                        pendingCount = 0,
                        conflictedCount = 0,
                        lastSuccessfulSyncAt = null,
                        lastError = SyncError.SessionExpired,
                        isSyncInProgress = false,
                        isFirebaseConfigured = remoteRepository.isConfigured,
                    ),
                )

                AuthSession.Loading,
                AuthSession.Unauthenticated,
                -> flowOf(
                    SyncStateSummary(
                        ownerScope = OwnerScope.DeviceLocal,
                        status = SyncStatus.LOCAL_ONLY,
                        pendingCount = 0,
                        conflictedCount = 0,
                        lastSuccessfulSyncAt = null,
                        lastError = null,
                        isSyncInProgress = false,
                        isFirebaseConfigured = remoteRepository.isConfigured,
                    ),
                )
            }
        }

    override fun observeConflicts(
        ownerScope: OwnerScope,
    ): Flow<AppOutcome<List<ConflictSnapshot>, SyncError>> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(AppOutcome.Success(emptyList()))
        }
        return localStore.observeConflicts(ownerScope)
            .map<List<ConflictSnapshot>, AppOutcome<List<ConflictSnapshot>, SyncError>> {
                AppOutcome.Success(it)
            }
    }

    override suspend fun syncNow(): AppOutcome<SyncRunOutcome, SyncError> = syncEngine.sync()

    override fun scheduleBackgroundSyncIfNeeded() {
        val session = authRepository.currentSession()
        if (session is AuthSession.Authenticated && remoteRepository.isConfigured) {
            scheduleTrigger.scheduleSyncForAccount(OwnerScope.Account(session.account.userId))
        }
    }

    override suspend fun cancelAccountSync(ownerScope: OwnerScope.Account) {
        scheduleTrigger.cancelSyncForAccount(ownerScope)
        syncEngine.awaitIdleForOwner(ownerScope.accountId)
    }

    override suspend fun clearAccountPartition(ownerScope: OwnerScope.Account): AppOutcome<Unit, SyncError> = try {
        localStore.clearAccountPartition(ownerScope)
        AppOutcome.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        AppOutcome.Failure(SyncError.StorageFailure)
    }

    private fun buildAuthenticatedSummary(
        scope: OwnerScope.Account,
        pendingCount: Int,
        conflictedCount: Int,
        metadataSnap: SyncMetadataSnapshot?,
        isSyncing: Boolean,
    ): SyncStateSummary {
        val lastStatus = metadataSnap?.lastSyncStatus ?: SyncMetadataStatus.IDLE
        val lastError = metadataSnap?.lastError
        val derivedStatus = when {
            isSyncing -> SyncStatus.SYNCING
            conflictedCount > 0 -> SyncStatus.CONFLICTED
            lastStatus == SyncMetadataStatus.FAILED -> SyncStatus.FAILED
            pendingCount > 0 -> SyncStatus.PENDING
            else -> SyncStatus.SYNCED
        }
        return SyncStateSummary(
            ownerScope = scope,
            status = derivedStatus,
            pendingCount = pendingCount,
            conflictedCount = conflictedCount,
            lastSuccessfulSyncAt = metadataSnap?.metadata?.lastSuccessfulSyncAt,
            lastError = if (derivedStatus == SyncStatus.FAILED) lastError else null,
            isSyncInProgress = isSyncing,
            isFirebaseConfigured = remoteRepository.isConfigured,
        )
    }
}
