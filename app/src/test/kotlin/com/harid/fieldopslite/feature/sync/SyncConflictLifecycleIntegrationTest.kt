package com.harid.fieldopslite.feature.sync

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.data.engine.InMemorySyncLocalStore
import com.harid.fieldopslite.feature.sync.data.engine.TaskSyncEngine
import com.harid.fieldopslite.feature.sync.data.repository.OfflineConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.task.data.remote.FirestoreTaskRepository
import com.harid.fieldopslite.feature.task.data.remote.InMemoryTaskRemoteDataSource
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.TestDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.RemoteTaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * End-to-end reliability integration test covering Features 002, 006, 007, 008, and 009 (`FR-001`, `FR-002`):
 * offline tasks -> push -> concurrent remote edit + remote deletion -> conflict detection ->
 * KeepLocal + SaveAsNewTask offline resolution -> final sync -> permanent tombstones + account isolation.
 */
class SyncConflictLifecycleIntegrationTest {
    @Test
    fun `FR-001 FR-002 end-to-end offline sync, conflicts, resolutions, tombstones, and account switch`() = runTest {
        val accountAIdentity = AccountIdentity("uid-a", "a@fieldops.test")
        val accountBIdentity = AccountIdentity("uid-b", "b@fieldops.test")
        val scopeA = OwnerScope.Account(accountAIdentity.userId)
        val scopeB = OwnerScope.Account(accountBIdentity.userId)

        val t0 = Instant.parse("2026-12-22T08:00:00Z")
        val timeProvider = FakeTimeProvider(t0)
        val idGenerator = FakeIdGenerator("e2e")
        val authRepository = FakeAuthRepository(
            initialSession = AuthSession.Authenticated(accountAIdentity),
        )
        val remoteDataSource = InMemoryTaskRemoteDataSource(
            isConfigured = true,
            authenticatedUserId = accountAIdentity.userId,
            timeProvider = timeProvider,
        )
        val remoteRepository = FirestoreTaskRepository(
            remoteDataSource = remoteDataSource,
            validator = RemoteTaskValidator(TaskValidator()),
            cursorCodec = RemoteCursorCodec(),
        )
        val localStore = InMemorySyncLocalStore()
        val syncEngine = TaskSyncEngine(
            authRepository = authRepository,
            remoteRepository = remoteRepository,
            localStore = localStore,
            cursorCodec = RemoteCursorCodec(),
            idGenerator = idGenerator,
            timeProvider = timeProvider,
            dispatcherProvider = TestDispatcherProvider(),
        )
        val conflictRepository = OfflineConflictResolutionRepository(
            authRepository = authRepository,
            localStore = localStore,
            idGenerator = idGenerator,
            timeProvider = timeProvider,
        )

        // 1. Offline create 2 tasks under account A and sync initial baseline to Firestore
        localStore.seedTask(
            Task("t-edit", scopeA, "Check valve", "v1", TaskPriority.MEDIUM, TaskStatus.TODO, null, t0, t0, null, 0L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-c1",
                ownerScope = scopeA,
                taskId = "t-edit",
                operationType = PendingOperationType.CREATE,
                baseRevision = 0L,
                sequenceNumber = 1L,
                title = "Check valve",
                description = "v1",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = t0,
                updatedAt = t0,
            ),
        )
        localStore.seedTask(
            Task("t-del", scopeA, "Flush tank", "v1", TaskPriority.LOW, TaskStatus.TODO, null, t0, t0, null, 0L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-c2",
                ownerScope = scopeA,
                taskId = "t-del",
                operationType = PendingOperationType.CREATE,
                baseRevision = 0L,
                sequenceNumber = 2L,
                title = "Flush tank",
                description = "v1",
                priority = TaskPriority.LOW,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = t0,
                updatedAt = t0,
            ),
        )

        val initialSync = syncEngine.sync() as AppOutcome.Success<SyncRunOutcome>
        assertEquals(SyncRunOutcome.Succeeded(pushedCount = 2, pulledCount = 2, conflictCount = 0), initialSync.value)

        // 2. Concurrent remote updates/deletions happen on another device while device edits locally offline
        timeProvider.setNow(t0.plusSeconds(10))
        remoteRepository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = accountAIdentity.userId,
                taskId = "t-edit",
                operationId = "op-other-edit",
                expectedRevision = 1L,
                draft = TaskDraft("Remote valve", "v2", TaskPriority.HIGH, TaskStatus.TODO, null),
                clientUpdatedAt = timeProvider.now(),
            ),
        )
        remoteRepository.deleteTask(
            RemoteDeleteTaskRequest(
                ownerId = accountAIdentity.userId,
                taskId = "t-del",
                operationId = "op-other-del",
                expectedRevision = 1L,
                deletedAt = timeProvider.now(),
            ),
        )

        timeProvider.setNow(t0.plusSeconds(20))
        localStore.seedTask(
            Task("t-edit", scopeA, "Local valve", "v1", TaskPriority.MEDIUM, TaskStatus.IN_PROGRESS, null, t0, timeProvider.now(), null, 1L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-u1",
                ownerScope = scopeA,
                taskId = "t-edit",
                operationType = PendingOperationType.UPDATE,
                baseRevision = 1L,
                sequenceNumber = 3L,
                title = "Local valve",
                description = "v1",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.IN_PROGRESS,
                dueDate = null,
                deletedAt = null,
                createdAt = t0,
                updatedAt = timeProvider.now(),
            ),
        )
        localStore.seedTask(
            Task("t-del", scopeA, "Local flush notes", "kept", TaskPriority.HIGH, TaskStatus.IN_PROGRESS, null, t0, timeProvider.now(), null, 1L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-u2",
                ownerScope = scopeA,
                taskId = "t-del",
                operationType = PendingOperationType.UPDATE,
                baseRevision = 1L,
                sequenceNumber = 4L,
                title = "Local flush notes",
                description = "kept",
                priority = TaskPriority.HIGH,
                status = TaskStatus.IN_PROGRESS,
                dueDate = null,
                deletedAt = null,
                createdAt = t0,
                updatedAt = timeProvider.now(),
            ),
        )

        // 3. Sync detects both conflicts cleanly without overwriting local versions
        val conflictSync = syncEngine.sync() as AppOutcome.Success<SyncRunOutcome>
        val conflictRun = conflictSync.value as SyncRunOutcome.Succeeded
        assertEquals(2, conflictRun.conflictCount)
        assertEquals(2, localStore.allConflictsFor(scopeA).size)

        // 4. Resolve offline: KeepLocal on t-edit; SaveAsNewTask on t-del
        timeProvider.setNow(t0.plusSeconds(30))
        val keepLocalOutcome = conflictRepository.resolveConflict(
            scopeA,
            "t-edit",
            ConflictResolutionChoice.KeepLocal,
        ) as AppOutcome.Success<ConflictResolutionResult>
        assertTrue(keepLocalOutcome.value.queuedForSync)

        val saveNewOutcome = conflictRepository.resolveConflict(
            scopeA,
            "t-del",
            ConflictResolutionChoice.SaveAsNewTask(
                TaskDraft("Local flush notes", "kept", TaskPriority.HIGH, TaskStatus.IN_PROGRESS, null),
            ),
        ) as AppOutcome.Success<ConflictResolutionResult>
        val freshTaskId = saveNewOutcome.value.createdNewTaskId!!
        assertTrue(freshTaskId != "t-del")

        // 5. Final sync pushes KeepLocal & fresh CREATE while original t-del remains permanently tombstoned
        timeProvider.setNow(t0.plusSeconds(40))
        val finalSync = syncEngine.sync() as AppOutcome.Success<SyncRunOutcome>
        assertEquals(SyncRunOutcome.Succeeded(pushedCount = 2, pulledCount = 2, conflictCount = 0), finalSync.value)
        assertEquals(0, localStore.allConflictsFor(scopeA).size)
        assertEquals(0, localStore.allPendingFor(scopeA).size)

        assertEquals("Local valve", localStore.getTaskIncludingDeleted(scopeA, "t-edit")?.title)
        assertNotNull(localStore.getTaskIncludingDeleted(scopeA, "t-del")?.deletedAt)
        val newLocalTask = localStore.getTaskIncludingDeleted(scopeA, freshTaskId)
        assertNotNull(newLocalTask)
        assertNull(newLocalTask?.deletedAt)
        assertEquals(1L, newLocalTask?.revision)

        // 6. Account switch leaves account A isolated and account B empty
        authRepository.setSession(AuthSession.Authenticated(accountBIdentity))
        remoteDataSource.authenticatedUserId = accountBIdentity.userId
        assertTrue(localStore.allTasksFor(scopeB).isEmpty())
        assertTrue(localStore.allConflictsFor(scopeB).isEmpty())
    }
}
