package com.harid.fieldopslite.feature.sync.data

import app.cash.turbine.test
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.data.engine.InMemorySyncLocalStore
import com.harid.fieldopslite.feature.sync.data.engine.TaskSyncEngine
import com.harid.fieldopslite.feature.sync.data.local.SyncMetadataStatus
import com.harid.fieldopslite.feature.sync.data.mapper.SyncErrorMapper
import com.harid.fieldopslite.feature.sync.data.repository.OfflineSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.FakeTaskRemoteRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.TestDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class OfflineSyncRepositoryTest {
    @Test
    fun `FR-009 maps RemoteTaskError and TaskError to SyncError cleanly`() {
        assertEquals(SyncError.NetworkUnavailable, SyncErrorMapper.fromRemote(RemoteTaskError.NetworkUnavailable))
        assertEquals(SyncError.ServiceUnavailable, SyncErrorMapper.fromRemote(RemoteTaskError.Unavailable))
        assertEquals(SyncError.RateLimited, SyncErrorMapper.fromRemote(RemoteTaskError.RateLimited))
        assertEquals(SyncError.Unauthenticated, SyncErrorMapper.fromRemote(RemoteTaskError.Unauthenticated))
        assertEquals(SyncError.PermissionDenied, SyncErrorMapper.fromRemote(RemoteTaskError.PermissionDenied))
        assertEquals(SyncError.FirebaseNotConfigured, SyncErrorMapper.fromRemote(RemoteTaskError.FirebaseNotConfigured))
        assertEquals(SyncError.StorageFailure, SyncErrorMapper.fromTask(TaskError.StorageFailure))
    }

    @Test
    fun `FR-008 FR-013 US3 observes LOCAL_ONLY, PENDING, FAILED, CONFLICTED, and SYNCED states accurately`() = runTest {
        val now = Instant.parse("2026-12-21T10:00:00Z")
        val authRepository = FakeAuthRepository(AuthSession.Unauthenticated)
        val outboxRepository = FakeTaskOutboxRepository()
        val remoteRepository = FakeTaskRemoteRepository()
        val localStore = InMemorySyncLocalStore()
        val syncEngine = TaskSyncEngine(
            authRepository = authRepository,
            remoteRepository = remoteRepository,
            localStore = localStore,
            cursorCodec = RemoteCursorCodec(),
            idGenerator = FakeIdGenerator(),
            timeProvider = FakeTimeProvider(now),
            dispatcherProvider = TestDispatcherProvider(),
        )
        var scheduledCount = 0
        val repo = OfflineSyncRepository(
            authRepository = authRepository,
            outboxRepository = outboxRepository,
            remoteRepository = remoteRepository,
            localStore = localStore,
            syncEngine = syncEngine,
            scheduleTrigger = { scheduledCount += 1 },
        )

        repo.observeSyncSummary().test {
            assertEquals(SyncStatus.LOCAL_ONLY, awaitItem().status)

            val scope = OwnerScope.Account("uid-1")
            authRepository.setSession(AuthSession.Authenticated(AccountIdentity("uid-1", "a@example.com")))
            assertEquals(SyncStatus.SYNCED, awaitItem().status)

            // Pending outbox change -> PENDING
            outboxRepository.setPendingChanges(
                listOf(
                    PendingChange(
                        operationId = "op-1",
                        ownerScope = scope,
                        taskId = "t-1",
                        operationType = PendingOperationType.CREATE,
                        baseRevision = 0L,
                        sequenceNumber = 1L,
                        title = "Task",
                        description = "",
                        priority = TaskPriority.MEDIUM,
                        status = TaskStatus.TODO,
                        dueDate = null,
                        deletedAt = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
                ),
            )
            val pendingState = awaitItem()
            assertEquals(SyncStatus.PENDING, pendingState.status)
            assertEquals(1, pendingState.pendingCount)

            // Last sync failed -> FAILED
            localStore.saveSyncStatus(scope, SyncMetadataStatus.FAILED, SyncError.NetworkUnavailable, now)
            val failedState = awaitItem()
            assertEquals(SyncStatus.FAILED, failedState.status)
            assertEquals(SyncError.NetworkUnavailable, failedState.lastError)

            // Conflict present -> CONFLICTED takes top visibility
            val task = Task("t-1", scope, "Local", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 1L)
            localStore.seedTask(task)
            localStore.recordConflictAndClearOutbox(
                ownerScope = scope,
                conflictId = "c-1",
                operationIdToClear = null,
                remoteRecord = RemoteTaskRecord(task.copy(title = "Remote", revision = 2L), now, "op-r"),
                detectedAt = now,
            )
            val conflictedState = awaitItem()
            assertEquals(SyncStatus.CONFLICTED, conflictedState.status)
            assertEquals(1, conflictedState.conflictedCount)
        }

        repo.scheduleBackgroundSyncIfNeeded()
        assertEquals(1, scheduledCount)
    }

    @Test
    fun `FR-003 FR-005 clearAccountPartition cancels sync and purges only deleted account rows`() = runTest {
        val now = Instant.parse("2026-12-21T10:00:00Z")
        val aliceScope = OwnerScope.Account("uid-a")
        val bobScope = OwnerScope.Account("uid-b")
        val authRepository = FakeAuthRepository(AuthSession.Authenticated(AccountIdentity("uid-a", "a@example.com")))
        val outboxRepository = FakeTaskOutboxRepository()
        val remoteRepository = FakeTaskRemoteRepository()
        val localStore = InMemorySyncLocalStore()
        val syncEngine = TaskSyncEngine(
            authRepository = authRepository,
            remoteRepository = remoteRepository,
            localStore = localStore,
            cursorCodec = RemoteCursorCodec(),
            idGenerator = FakeIdGenerator(),
            timeProvider = FakeTimeProvider(now),
            dispatcherProvider = TestDispatcherProvider(),
        )
        val cancelledScopes = mutableListOf<OwnerScope.Account>()
        val trigger = object : com.harid.fieldopslite.feature.task.domain.repository.SyncScheduleTrigger {
            override fun scheduleSyncForAccount(ownerScope: OwnerScope.Account) {}

            override fun cancelSyncForAccount(ownerScope: OwnerScope.Account) {
                cancelledScopes += ownerScope
            }
        }
        val repo = OfflineSyncRepository(
            authRepository = authRepository,
            outboxRepository = outboxRepository,
            remoteRepository = remoteRepository,
            localStore = localStore,
            syncEngine = syncEngine,
            scheduleTrigger = trigger,
        )

        val aliceTask = Task("t-a", aliceScope, "Alice", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 1L)
        val bobTask = Task("t-b", bobScope, "Bob", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 1L)
        val localTask = Task("t-local", OwnerScope.DeviceLocal, "Local", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 0L)
        localStore.seedTask(aliceTask)
        localStore.seedTask(bobTask)
        localStore.seedTask(localTask)
        localStore.saveSyncStatus(aliceScope, SyncMetadataStatus.SYNCED, null, now)
        localStore.saveSyncStatus(bobScope, SyncMetadataStatus.SYNCED, null, now)

        repo.cancelAccountSync(aliceScope)
        assertEquals(listOf(aliceScope), cancelledScopes)

        val result = repo.clearAccountPartition(aliceScope)
        assertEquals(com.harid.fieldopslite.core.common.AppOutcome.Success(Unit), result)
        assertEquals(0, localStore.allTasksFor(aliceScope).size)
        assertEquals(1, localStore.allTasksFor(bobScope).size)
        assertEquals(1, localStore.allTasksFor(OwnerScope.DeviceLocal).size)
    }
}
