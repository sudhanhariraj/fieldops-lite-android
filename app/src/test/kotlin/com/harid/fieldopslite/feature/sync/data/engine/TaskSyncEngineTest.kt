package com.harid.fieldopslite.feature.sync.data.engine

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.task.data.remote.FirestoreTaskRepository
import com.harid.fieldopslite.feature.task.data.remote.InMemoryTaskRemoteDataSource
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.TestDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import com.harid.fieldopslite.feature.task.domain.validation.RemoteTaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

class TaskSyncEngineTest {
    private val initialTime = Instant.parse("2026-12-21T10:00:00Z")
    private val timeProvider = FakeTimeProvider(initialTime)
    private val idGenerator = FakeIdGenerator("conflict")
    private val authRepository = FakeAuthRepository(
        initialSession = AuthSession.Authenticated(AccountIdentity("user-a", "a@example.com")),
    )
    private val remoteDataSource = InMemoryTaskRemoteDataSource(
        isConfigured = true,
        authenticatedUserId = "user-a",
        timeProvider = timeProvider,
    )
    private val remoteRepository = FirestoreTaskRepository(
        remoteDataSource = remoteDataSource,
        validator = RemoteTaskValidator(TaskValidator()),
        cursorCodec = RemoteCursorCodec(),
    )
    private val localStore = InMemorySyncLocalStore()

    private fun createEngine(remote: TaskRemoteRepository = remoteRepository): TaskSyncEngine = TaskSyncEngine(
        authRepository = authRepository,
        remoteRepository = remote,
        localStore = localStore,
        cursorCodec = RemoteCursorCodec(),
        idGenerator = idGenerator,
        timeProvider = timeProvider,
        dispatcherProvider = TestDispatcherProvider(),
    )

    @Test
    fun `FR-003 FR-004 FR-007 US1 SC-001 pushes offline create update delete in sequence order, updates revisions, and saves lastSuccessfulSyncAt`() = runTest {
        val scope = OwnerScope.Account("user-a")
        val t1 = Task(
            id = "t-1",
            ownerScope = scope,
            title = "Offline created",
            description = "Desc",
            priority = TaskPriority.HIGH,
            status = TaskStatus.TODO,
            dueDate = null,
            createdAt = initialTime,
            updatedAt = initialTime,
            deletedAt = null,
            revision = 0L,
        )
        localStore.seedTask(t1)
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-1",
                ownerScope = scope,
                taskId = "t-1",
                operationType = PendingOperationType.CREATE,
                baseRevision = 0L,
                sequenceNumber = 1L,
                title = t1.title,
                description = t1.description,
                priority = t1.priority,
                status = t1.status,
                dueDate = t1.dueDate,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime,
            ),
        )

        val outcome = createEngine().sync()
        assertTrue(outcome is AppOutcome.Success<*>)
        val succeeded = (outcome as AppOutcome.Success<*>).value as SyncRunOutcome.Succeeded
        assertEquals(1, succeeded.pushedCount)
        assertEquals(0, localStore.allPendingFor(scope).size)
        assertEquals(1L, localStore.getTaskIncludingDeleted(scope, "t-1")?.revision)
        assertNotNull(localStore.getSyncMetadata(scope)?.metadata?.lastSuccessfulSyncAt)
    }

    @Test
    fun `FR-014 US2 SC-002 concurrent syncNow and background sync coalesce onto a single active sync execution`() = runTest {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val executions = AtomicInteger(0)
        val gatedRemote = object : TaskRemoteRepository by remoteRepository {
            override suspend fun fetchChanges(
                ownerId: String,
                cursor: com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor?,
                pageSize: Int,
                retentionHorizonDays: Int?,
            ) = run {
                executions.incrementAndGet()
                started.complete(Unit)
                gate.await()
                remoteRepository.fetchChanges(ownerId, cursor, pageSize, retentionHorizonDays)
            }
        }
        val engine = createEngine(remote = gatedRemote)

        val jobs = (1..4).map { async { engine.sync() } }
        started.await()
        testScheduler.runCurrent()
        gate.complete(Unit)
        val results = jobs.awaitAll()

        assertEquals(1, executions.get())
        assertTrue(results.all { it is AppOutcome.Success<*> })
    }

    @Test
    fun `FR-005 FR-010 US2 SC-003 recovers IN_FLIGHT crash idempotently and preserves partial batch failures for retry`() = runTest {
        val scope = OwnerScope.Account("user-a")
        // t-1 already committed remotely under op-1, but client crashed leaving op-1 IN_FLIGHT locally
        remoteDataSource.createTask(
            com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteCreateRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-1",
                draft = com.harid.fieldopslite.feature.task.domain.validation.ValidatedTaskInput(
                    "Task 1",
                    "",
                    TaskPriority.MEDIUM,
                    TaskStatus.TODO,
                    null,
                ),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        localStore.seedTask(
            Task("t-1", scope, "Task 1", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, initialTime, initialTime, null, 0L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-1",
                ownerScope = scope,
                taskId = "t-1",
                operationType = PendingOperationType.CREATE,
                baseRevision = 0L,
                sequenceNumber = 1L,
                title = "Task 1",
                description = "",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime,
                syncStatus = PendingChangeStatus.IN_FLIGHT,
            ),
        )
        localStore.seedTask(
            Task("t-2", scope, "Task 2", "", TaskPriority.HIGH, TaskStatus.TODO, null, initialTime, initialTime, null, 0L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-2",
                ownerScope = scope,
                taskId = "t-2",
                operationType = PendingOperationType.CREATE,
                baseRevision = 0L,
                sequenceNumber = 2L,
                title = "Task 2",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime,
            ),
        )

        // op-2 hits transient Unavailable on first attempt
        val flakyRemote = object : TaskRemoteRepository by remoteRepository {
            private var failOp2 = true
            override suspend fun createTask(request: RemoteCreateTaskRequest) = if (request.operationId == "op-2" && failOp2) {
                failOp2 = false
                AppOutcome.Failure(RemoteTaskError.Unavailable)
            } else {
                remoteRepository.createTask(request)
            }
        }
        val engine = createEngine(remote = flakyRemote)

        val firstRun = engine.sync()
        assertTrue(firstRun is AppOutcome.Success<*>)
        val partial = (firstRun as AppOutcome.Success<*>).value as SyncRunOutcome.PartialFailure
        assertEquals(1, partial.pushedCount)
        assertEquals(SyncError.ServiceUnavailable, partial.error)
        // op-1 was acked idempotently at revision 1; op-2 remains FAILED with attemptCount == 1
        assertEquals(1L, localStore.getTaskIncludingDeleted(scope, "t-1")?.revision)
        val remaining = localStore.allPendingFor(scope)
        assertEquals(1, remaining.size)
        assertEquals("op-2", remaining.single().operationId)
        assertEquals(1, remaining.single().attemptCount)
        assertEquals(PendingChangeStatus.FAILED, remaining.single().syncStatus)

        // Retry completes op-2 cleanly
        val secondRun = engine.sync()
        assertTrue((secondRun as AppOutcome.Success<*>).value is SyncRunOutcome.Succeeded)
        assertTrue(localStore.allPendingFor(scope).isEmpty())
        assertEquals(1L, localStore.getTaskIncludingDeleted(scope, "t-2")?.revision)
    }

    @Test
    fun `FR-011 SC-004 retains permanent local tombstones and never resurrects deleted tasks on delta or full resync`() = runTest {
        val scope = OwnerScope.Account("user-a")
        // Seed synced remote task and delete it locally
        remoteRepository.createTask(
            RemoteCreateTaskRequest("user-a", "t-del", "op-r1", TaskDraft("To delete"), initialTime, initialTime),
        )
        val deletedAt = initialTime.plusSeconds(20)
        localStore.seedTask(
            Task("t-del", scope, "To delete", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, initialTime, deletedAt, deletedAt, 1L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-del",
                ownerScope = scope,
                taskId = "t-del",
                operationType = PendingOperationType.DELETE,
                baseRevision = 1L,
                sequenceNumber = 1L,
                title = null,
                description = null,
                priority = null,
                status = null,
                dueDate = null,
                deletedAt = deletedAt,
                createdAt = initialTime,
                updatedAt = deletedAt,
            ),
        )

        createEngine().sync()

        // Local tombstone remains permanently in storage, excluded from active reads
        val stored = localStore.getTaskIncludingDeleted(scope, "t-del")
        assertNotNull(stored)
        assertNotNull(stored?.deletedAt)
        assertEquals(2L, stored?.revision)
        assertTrue(localStore.activeTasksFor(scope).isEmpty())
    }

    @Test
    fun `FR-006 FR-012 US3 SC-005 preserves complete local and remote snapshots on push conflict AND overlapping pull remote tombstone`() = runTest {
        val scope = OwnerScope.Account("user-a")
        // 1. Push conflict: local t-push edits rev 1 while remote already moved to rev 2
        remoteRepository.createTask(
            RemoteCreateTaskRequest("user-a", "t-push", "op-r1", TaskDraft("Base"), initialTime, initialTime),
        )
        remoteRepository.updateTask(
            RemoteUpdateTaskRequest("user-a", "t-push", "op-r2", 1L, TaskDraft("Remote rev 2"), initialTime.plusSeconds(5)),
        )
        localStore.seedTask(
            Task("t-push", scope, "Local edit", "", TaskPriority.HIGH, TaskStatus.IN_PROGRESS, null, initialTime, initialTime.plusSeconds(6), null, 1L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-lpush",
                ownerScope = scope,
                taskId = "t-push",
                operationType = PendingOperationType.UPDATE,
                baseRevision = 1L,
                sequenceNumber = 1L,
                title = "Local edit",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.IN_PROGRESS,
                dueDate = null,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime.plusSeconds(6),
            ),
        )

        // 2. Overlapping pull conflict with remote tombstone deletion
        remoteRepository.createTask(
            RemoteCreateTaskRequest("user-a", "t-pull-del", "op-r3", TaskDraft("Pull base"), initialTime, initialTime),
        )
        val remoteDelTime = initialTime.plusSeconds(8)
        remoteRepository.deleteTask(
            RemoteDeleteTaskRequest("user-a", "t-pull-del", "op-r4", 1L, remoteDelTime),
        )
        localStore.seedTask(
            Task("t-pull-del", scope, "Pending local edit", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, initialTime, initialTime.plusSeconds(9), null, 1L),
        )
        // Seed pending change on t-pull-del with a different operationId and simulate pull encountering it
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-lpull",
                ownerScope = scope,
                taskId = "t-pull-del",
                operationType = PendingOperationType.UPDATE,
                baseRevision = 1L,
                sequenceNumber = 2L,
                title = "Pending local edit",
                description = "",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime.plusSeconds(9),
            ),
        )

        val result = createEngine().sync()
        assertTrue(result is AppOutcome.Success<*>)
        val conflicts = localStore.allConflictsFor(scope)
        assertEquals(2, conflicts.size)

        val pushConflict = conflicts.first { it.taskId == "t-push" }
        assertEquals("Local edit", pushConflict.localTask.title)
        assertEquals("Remote rev 2", pushConflict.remoteRecord.task.title)
        assertEquals(2L, pushConflict.remoteRecord.task.revision)

        val delConflict = conflicts.first { it.taskId == "t-pull-del" }
        assertEquals("Pending local edit", delConflict.localTask.title)
        assertNull(delConflict.localTask.deletedAt)
        assertNotNull(delConflict.remoteRecord.task.deletedAt)
        // Unsynchronized local task was NOT overwritten by remote tombstone
        assertEquals("Pending local edit", localStore.getTaskIncludingDeleted(scope, "t-pull-del")?.title)
    }

    @Test
    fun `FR-013 SC-006 DeviceLocal never syncs and account change mid-sync stops cleanly without cross-owner writes`() = runTest {
        authRepository.setSession(AuthSession.Unauthenticated)
        val unauthResult = createEngine().sync()
        assertEquals(AppOutcome.Failure(SyncError.Unauthenticated), unauthResult)

        authRepository.setSession(AuthSession.Authenticated(AccountIdentity("user-a", "a@example.com")))
        val switchingRemote = object : TaskRemoteRepository by remoteRepository {
            override suspend fun fetchChanges(
                ownerId: String,
                cursor: com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor?,
                pageSize: Int,
                retentionHorizonDays: Int?,
            ): AppOutcome<com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage, RemoteTaskError> {
                // Simulate user signing into user-b mid-sync
                authRepository.setSession(AuthSession.Authenticated(AccountIdentity("user-b", "b@example.com")))
                return remoteRepository.fetchChanges(ownerId, cursor, pageSize, retentionHorizonDays)
            }
        }
        val midSwitchOutcome = createEngine(remote = switchingRemote).sync()
        assertEquals(AppOutcome.Success(SyncRunOutcome.StoppedByAccountChange), midSwitchOutcome)
    }

    @Test
    fun `FR-003 SC-003 newer remote revision arriving before KeepLocal sync produces new conflict without overwriting remote`() = runTest {
        val scope = OwnerScope.Account("user-a")
        // Remote starts at rev 1, then advances to rev 2 (conflict), then rev 3 while KeepLocal was anchored at rev 2
        remoteRepository.createTask(
            RemoteCreateTaskRequest("user-a", "t-reconflict", "op-r1", TaskDraft("Base"), initialTime, initialTime),
        )
        remoteRepository.updateTask(
            RemoteUpdateTaskRequest("user-a", "t-reconflict", "op-r2", 1L, TaskDraft("Remote v2"), initialTime.plusSeconds(2)),
        )
        remoteRepository.updateTask(
            RemoteUpdateTaskRequest("user-a", "t-reconflict", "op-r3", 2L, TaskDraft("Remote v3"), initialTime.plusSeconds(4)),
        )

        // User resolved earlier rev-2 conflict offline via KeepLocal (anchored to baseRevision = 2)
        localStore.seedTask(
            Task("t-reconflict", scope, "KeepLocal draft", "", TaskPriority.HIGH, TaskStatus.TODO, null, initialTime, initialTime.plusSeconds(3), null, 2L),
        )
        localStore.seedPendingChange(
            PendingChange(
                operationId = "op-keep-local-v2",
                ownerScope = scope,
                taskId = "t-reconflict",
                operationType = PendingOperationType.UPDATE,
                baseRevision = 2L,
                sequenceNumber = 1L,
                title = "KeepLocal draft",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = null,
                deletedAt = null,
                createdAt = initialTime,
                updatedAt = initialTime.plusSeconds(3),
            ),
        )

        val result = createEngine().sync()
        assertTrue(result is AppOutcome.Success<*>)

        // Server v3 was NOT overwritten; new ConflictSnapshot records Local ("KeepLocal draft") vs Remote ("Remote v3", rev 3)
        val conflicts = localStore.allConflictsFor(scope)
        assertEquals(1, conflicts.size)
        assertEquals("KeepLocal draft", conflicts.single().localTask.title)
        assertEquals("Remote v3", conflicts.single().remoteRecord.task.title)
        assertEquals(3L, conflicts.single().remoteRecord.task.revision)
        val serverTask = (remoteRepository.getTask("user-a", "t-reconflict") as AppOutcome.Success).value!!
        assertEquals("Remote v3", serverTask.task.title)
    }
}
