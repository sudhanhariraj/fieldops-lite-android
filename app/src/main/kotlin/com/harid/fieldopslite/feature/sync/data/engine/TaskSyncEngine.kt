package com.harid.fieldopslite.feature.sync.data.engine

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.sync.data.local.SyncLocalStore
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataStatus
import com.harid.fieldopslite.feature.sync.data.mapper.SyncErrorMapper
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Single-flight runner boundary invoked by both manual foreground sync and WorkManager `SyncWorker`. */
fun interface SyncRunner {
    suspend fun sync(): AppOutcome<SyncRunOutcome, SyncError>
}

/**
 * Coordinates owner-scoped push-then-pull synchronization with single-flight execution coalescing
 * (`FR-001`–`FR-014`). Concurrent calls for the same authenticated owner reuse the active run
 * instead of spawning overlapping jobs.
 */
@Singleton
class TaskSyncEngine
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val remoteRepository: TaskRemoteRepository,
    private val localStore: SyncLocalStore,
    private val cursorCodec: RemoteCursorCodec,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) : SyncRunner {
    private val coordinatorLock = Mutex()
    private var activeOwnerId: String? = null
    private var activeDeferred: CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>? = null

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    override suspend fun sync(): AppOutcome<SyncRunOutcome, SyncError> {
        val ownerId = when (val session = authRepository.currentSession()) {
            is AuthSession.Authenticated -> session.account.userId
            AuthSession.Loading,
            AuthSession.Unauthenticated,
            -> return AppOutcome.Failure(SyncError.Unauthenticated)

            is AuthSession.SessionExpired -> return AppOutcome.Failure(SyncError.SessionExpired)
        }
        if (!remoteRepository.isConfigured) {
            return AppOutcome.Failure(SyncError.FirebaseNotConfigured)
        }

        while (true) {
            var joinExisting: CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>? = null
            var waitPreviousOwner: CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>? = null
            var ownedRun: CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>? = null

            coordinatorLock.withLock {
                val currentDeferred = activeDeferred
                if (currentDeferred != null) {
                    if (activeOwnerId == ownerId) {
                        joinExisting = currentDeferred
                    } else {
                        waitPreviousOwner = currentDeferred
                    }
                } else {
                    val created = CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>()
                    activeOwnerId = ownerId
                    activeDeferred = created
                    _isSyncing.value = true
                    ownedRun = created
                }
            }

            if (joinExisting != null) {
                return joinExisting.await()
            }
            if (waitPreviousOwner != null) {
                runCatching { waitPreviousOwner.await() }
                continue
            }

            val runHandle = ownedRun!!
            val result = try {
                withContext(dispatcherProvider.io) {
                    executeSyncForOwner(ownerId)
                }
            } catch (e: CancellationException) {
                coordinatorLock.withLock {
                    activeDeferred = null
                    activeOwnerId = null
                    _isSyncing.value = false
                }
                runHandle.cancel(e)
                throw e
            }

            coordinatorLock.withLock {
                activeDeferred = null
                activeOwnerId = null
                _isSyncing.value = false
            }
            runHandle.complete(result)
            return result
        }
    }

    suspend fun awaitIdleForOwner(ownerId: String) {
        val currentDeferred = coordinatorLock.withLock {
            if (activeOwnerId == ownerId) activeDeferred else null
        }
        if (currentDeferred != null) {
            runCatching { currentDeferred.await() }
        }
    }

    private suspend fun executeSyncForOwner(ownerId: String): AppOutcome<SyncRunOutcome, SyncError> {
        val scope = OwnerScope.Account(ownerId)
        val pendingChanges = localStore.getActionablePendingChanges(scope)
        var pushedCount = 0
        var pulledCount = 0
        var conflictCount = 0
        var pushFailureError: SyncError? = null

        for (op in pendingChanges) {
            if (!isOwnerStillActive(ownerId)) {
                return AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange)
            }
            if (localStore.hasConflict(scope, op.taskId)) {
                continue
            }

            localStore.markOperationInFlight(op.operationId, timeProvider.now())
            val localTask = localStore.getTaskIncludingDeleted(scope, op.taskId)

            val remoteOutcome = executePushOperation(ownerId, op, localTask)
            if (!isOwnerStillActive(ownerId)) {
                return AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange)
            }

            when (remoteOutcome) {
                is AppOutcome.Success -> when (val mutation = remoteOutcome.value) {
                    is RemoteMutationOutcome.Committed -> {
                        localStore.acknowledgePushSuccess(
                            ownerScope = scope,
                            operationId = op.operationId,
                            taskId = op.taskId,
                            committedRevision = mutation.record.task.revision,
                        )
                        pushedCount += 1
                    }

                    is RemoteMutationOutcome.Conflict -> {
                        localStore.recordConflictAndClearOutbox(
                            ownerScope = scope,
                            conflictId = idGenerator.newId(),
                            operationIdToClear = op.operationId,
                            remoteRecord = mutation.remoteRecord,
                            detectedAt = timeProvider.now(),
                        )
                        conflictCount += 1
                    }
                }

                is AppOutcome.Failure -> {
                    val remoteError = remoteOutcome.error
                    if (remoteError == RemoteTaskError.Unauthenticated) {
                        return AppOutcome.Failure(SyncError.Unauthenticated)
                    }
                    if (remoteError == RemoteTaskError.FirebaseNotConfigured) {
                        return AppOutcome.Failure(SyncError.FirebaseNotConfigured)
                    }
                    if (remoteError is RemoteTaskError.NotFound &&
                        op.operationType == PendingOperationType.DELETE &&
                        op.baseRevision == 0L
                    ) {
                        localStore.acknowledgePushSuccess(
                            ownerScope = scope,
                            operationId = op.operationId,
                            taskId = op.taskId,
                            committedRevision = 0L,
                        )
                        pushedCount += 1
                        continue
                    }

                    val mappedError = SyncErrorMapper.fromRemote(remoteError)
                    localStore.recordPushFailure(op.operationId, timeProvider.now())
                    if (pushFailureError == null) {
                        pushFailureError = mappedError
                    }
                    if (mappedError == SyncError.NetworkUnavailable) {
                        break
                    }
                }
            }
        }

        if (pushFailureError != null) {
            localStore.saveSyncStatus(scope, SyncMetadataStatus.FAILED, pushFailureError, timeProvider.now())
            return AppOutcome.Success(
                SyncRunOutcome.PartialFailure(
                    pushedCount = pushedCount,
                    pulledCount = pulledCount,
                    conflictCount = conflictCount,
                    error = pushFailureError,
                ),
            )
        }

        var cursor = localStore.getSyncMetadata(scope)?.metadata?.remoteCursor?.let(::RemoteTaskCursor)
        do {
            if (!isOwnerStillActive(ownerId)) {
                return AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange)
            }
            val pageOutcome = remoteRepository.fetchChanges(ownerId, cursor)
            if (!isOwnerStillActive(ownerId)) {
                return AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange)
            }
            when (pageOutcome) {
                is AppOutcome.Failure -> {
                    val syncError = SyncErrorMapper.fromRemote(pageOutcome.error)
                    if (syncError == SyncError.Unauthenticated || syncError == SyncError.FirebaseNotConfigured) {
                        return AppOutcome.Failure(syncError)
                    }
                    localStore.saveSyncStatus(scope, SyncMetadataStatus.FAILED, syncError, timeProvider.now())
                    return AppOutcome.Success(
                        SyncRunOutcome.PartialFailure(
                            pushedCount = pushedCount,
                            pulledCount = pulledCount,
                            conflictCount = conflictCount,
                            error = syncError,
                        ),
                    )
                }

                is AppOutcome.Success -> {
                    val page = pageOutcome.value
                    if (page.requiresFullResync) {
                        val recoveryOutcome = recoverViaFullSnapshot(ownerId, scope)
                        if (recoveryOutcome is AppOutcome.Failure) {
                            val syncError = recoveryOutcome.error
                            localStore.saveSyncStatus(scope, SyncMetadataStatus.FAILED, syncError, timeProvider.now())
                            return AppOutcome.Success(
                                SyncRunOutcome.PartialFailure(
                                    pushedCount = pushedCount,
                                    pulledCount = pulledCount,
                                    conflictCount = conflictCount,
                                    error = syncError,
                                ),
                            )
                        }
                        val stats = (recoveryOutcome as AppOutcome.Success).value
                        pulledCount += stats.appliedCount
                        conflictCount += stats.conflictCount
                        break
                    } else {
                        val stats = localStore.applyPulledPage(
                            ownerScope = scope,
                            records = page.records,
                            nextCursor = page.nextCursor?.value,
                            conflictIdGenerator = idGenerator::newId,
                            now = timeProvider.now(),
                        )
                        pulledCount += stats.appliedCount
                        conflictCount += stats.conflictCount
                        cursor = page.nextCursor
                    }
                    if (!page.hasMore) break
                }
            }
        } while (true)

        if (!isOwnerStillActive(ownerId)) {
            return AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange)
        }
        localStore.markSyncCompleted(scope, timeProvider.now())
        return AppOutcome.Success(
            SyncRunOutcome.Succeeded(
                pushedCount = pushedCount,
                pulledCount = pulledCount,
                conflictCount = conflictCount,
            ),
        )
    }

    private suspend fun recoverViaFullSnapshot(
        ownerId: String,
        scope: OwnerScope.Account,
    ): AppOutcome<com.harid.fieldopslite.feature.sync.data.local.PullPageApplyStats, SyncError> {
        val allRemote = mutableListOf<RemoteTaskRecord>()
        var pageToken: String? = null
        do {
            if (!isOwnerStillActive(ownerId)) {
                return AppOutcome.Failure(SyncError.Unauthenticated)
            }
            when (val snapOutcome = remoteRepository.fetchAllTasks(ownerId, pageToken)) {
                is AppOutcome.Failure -> return AppOutcome.Failure(SyncErrorMapper.fromRemote(snapOutcome.error))
                is AppOutcome.Success -> {
                    allRemote += snapOutcome.value.records
                    pageToken = snapOutcome.value.nextPageToken
                    if (!snapOutcome.value.hasMore) break
                }
            }
        } while (true)

        val latest = allRemote.maxWithOrNull(
            compareBy<RemoteTaskRecord> { it.serverUpdatedAt }.thenBy { it.task.id },
        )
        val newCursor = latest?.let { cursorCodec.encode(it.serverUpdatedAt, it.task.id).value }
        val stats = localStore.applyFullSnapshotRecovery(
            ownerScope = scope,
            remoteRecords = allRemote,
            nextCursor = newCursor,
            conflictIdGenerator = idGenerator::newId,
            now = timeProvider.now(),
        )
        return AppOutcome.Success(stats)
    }

    private suspend fun executePushOperation(
        ownerId: String,
        op: PendingChange,
        localTask: Task?,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = when (op.operationType) {
        PendingOperationType.CREATE -> remoteRepository.createTask(
            RemoteCreateTaskRequest(
                ownerId = ownerId,
                taskId = op.taskId,
                operationId = op.operationId,
                draft = buildDraft(op, localTask),
                clientCreatedAt = localTask?.createdAt ?: op.createdAt,
                clientUpdatedAt = op.updatedAt,
            ),
        )

        PendingOperationType.UPDATE -> remoteRepository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = ownerId,
                taskId = op.taskId,
                operationId = op.operationId,
                expectedRevision = op.baseRevision,
                draft = buildDraft(op, localTask),
                clientUpdatedAt = op.updatedAt,
            ),
        )

        PendingOperationType.DELETE -> remoteRepository.deleteTask(
            RemoteDeleteTaskRequest(
                ownerId = ownerId,
                taskId = op.taskId,
                operationId = op.operationId,
                expectedRevision = op.baseRevision,
                deletedAt = op.deletedAt ?: localTask?.deletedAt ?: op.updatedAt,
            ),
        )
    }

    private fun buildDraft(op: PendingChange, localTask: Task?): TaskDraft = TaskDraft(
        title = op.title ?: localTask?.title.orEmpty(),
        description = op.description ?: localTask?.description.orEmpty(),
        priority = op.priority ?: localTask?.priority ?: TaskPriority.MEDIUM,
        status = op.status ?: localTask?.status ?: TaskStatus.TODO,
        dueDate = op.dueDate ?: localTask?.dueDate,
    )

    private fun isOwnerStillActive(expectedOwnerId: String): Boolean {
        val session = authRepository.currentSession()
        return session is AuthSession.Authenticated && session.account.userId == expectedOwnerId
    }
}
