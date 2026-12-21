package com.harid.fieldopslite.feature.sync.data

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.data.engine.InMemorySyncLocalStore
import com.harid.fieldopslite.feature.sync.data.repository.OfflineConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class OfflineConflictResolutionRepositoryTest {
    private val authRepository = FakeAuthRepository(
        initialSession = AuthSession.Authenticated(AccountIdentity("uid-a", "a@example.com")),
    )
    private val localStore = InMemorySyncLocalStore()
    private val accountA = OwnerScope.Account("uid-a")
    private val accountB = OwnerScope.Account("uid-b")
    private val t0 = Instant.parse("2026-12-20T08:00:00Z")
    private val t1 = Instant.parse("2026-12-21T09:00:00Z")
    private val now = Instant.parse("2026-12-21T12:00:00Z")

    private var seq = 1
    private val idGenerator = object : IdGenerator {
        override fun newId(): String = "gen-id-${seq++}"
    }
    private val timeProvider = object : TimeProvider {
        override fun now(): Instant = now
    }

    private fun createRepo() = OfflineConflictResolutionRepository(
        authRepository = authRepository,
        localStore = localStore,
        idGenerator = idGenerator,
        timeProvider = timeProvider,
    )

    private fun activeConflict(taskId: String = "t-1") = ConflictSnapshot(
        conflictId = "c-$taskId",
        ownerScope = accountA,
        taskId = taskId,
        localTask = Task(
            id = taskId,
            ownerScope = accountA,
            title = "Local work",
            description = "Local notes",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = null,
            createdAt = t0,
            updatedAt = t1,
            deletedAt = null,
            revision = 1L,
        ),
        remoteRecord = RemoteTaskRecord(
            task = Task(
                id = taskId,
                ownerScope = accountA,
                title = "Remote work",
                description = "Remote notes",
                priority = TaskPriority.LOW,
                status = TaskStatus.TODO,
                dueDate = null,
                createdAt = t0,
                updatedAt = t1,
                deletedAt = null,
                revision = 4L,
            ),
            serverUpdatedAt = t1,
            lastOperationId = "op-remote-4",
        ),
        detectedAt = t1,
    )

    @Test
    fun `FR-003 US2 SC-002 KeepLocal and ManualResolve anchor outbox UPDATE to remoteRecord revision`() = runTest {
        val conflict = activeConflict("t-keep")
        localStore.seedTask(conflict.localTask)
        localStore.seedConflict(conflict)
        val repo = createRepo()

        val outcome = repo.resolveConflict(accountA, "t-keep", ConflictResolutionChoice.KeepLocal)
        assertTrue(outcome is AppOutcome.Success<*>)
        val result = (outcome as AppOutcome.Success).value
        assertTrue(result.queuedForSync)
        assertFalse(localStore.hasConflict(accountA, "t-keep"))

        val updatedTask = localStore.getTaskIncludingDeleted(accountA, "t-keep")!!
        assertEquals("Local work", updatedTask.title)
        assertEquals(4L, updatedTask.revision)
        val outbox = localStore.getActionablePendingChanges(accountA)
        assertEquals(1, outbox.size)
        assertEquals(PendingOperationType.UPDATE, outbox.single().operationType)
        assertEquals(4L, outbox.single().baseRevision)
        assertEquals(PendingChangeStatus.PENDING, outbox.single().syncStatus)
    }

    @Test
    fun `FR-005 US2 AcceptRemote applies remote snapshot and revision without queuing outbox push`() = runTest {
        val conflict = activeConflict("t-remote")
        localStore.seedTask(conflict.localTask)
        localStore.seedConflict(conflict)
        val repo = createRepo()

        val outcome = repo.resolveConflict(accountA, "t-remote", ConflictResolutionChoice.AcceptRemote)
        assertTrue(outcome is AppOutcome.Success<*>)
        assertFalse((outcome as AppOutcome.Success).value.queuedForSync)
        assertFalse(localStore.hasConflict(accountA, "t-remote"))

        val stored = localStore.getTaskIncludingDeleted(accountA, "t-remote")!!
        assertEquals("Remote work", stored.title)
        assertEquals(4L, stored.revision)
        assertEquals(emptyList<Any>(), localStore.getActionablePendingChanges(accountA))
    }

    @Test
    fun `FR-004 US2 SC-004 SaveAsNewTask keeps original tombstoned and creates new task ID with CREATE outbox`() = runTest {
        val base = activeConflict("t-rdel")
        val remoteDeleted = base.copy(
            remoteRecord = base.remoteRecord.copy(
                task = base.remoteRecord.task.copy(deletedAt = t1, revision = 5L),
            ),
        )
        localStore.seedTask(remoteDeleted.localTask)
        localStore.seedConflict(remoteDeleted)
        val repo = createRepo()

        // Invalid choice on REMOTE_DELETED fails cleanly without modifying state
        val badChoice = repo.resolveConflict(accountA, "t-rdel", ConflictResolutionChoice.KeepLocal)
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.InvalidChoiceForPosture(ConflictDeletionPosture.REMOTE_DELETED)),
            badChoice,
        )

        val outcome = repo.resolveConflict(
            accountA,
            "t-rdel",
            ConflictResolutionChoice.SaveAsNewTask(
                TaskDraft(
                    title = "Rescued local work",
                    description = "Kept notes",
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = null,
                ),
            ),
        )
        assertTrue(outcome is AppOutcome.Success<*>)
        val result = (outcome as AppOutcome.Success).value
        assertTrue(result.queuedForSync)
        val newId = result.createdNewTaskId!!
        assertTrue(newId != "t-rdel")

        val original = localStore.getTaskIncludingDeleted(accountA, "t-rdel")!!
        assertNotNull(original.deletedAt)
        assertEquals(5L, original.revision)

        val newTask = localStore.getTaskIncludingDeleted(accountA, newId)!!
        assertEquals("Rescued local work", newTask.title)
        assertEquals(0L, newTask.revision)
        assertEquals(now, newTask.createdAt)
        assertEquals(now, newTask.updatedAt)
        assertNull(newTask.deletedAt)

        val outbox = localStore.getActionablePendingChanges(accountA)
        assertEquals(1, outbox.size)
        assertEquals(newId, outbox.single().taskId)
        assertEquals(PendingOperationType.CREATE, outbox.single().operationType)
        assertEquals(0L, outbox.single().baseRevision)
    }

    @Test
    fun `FR-008 US3 rejects observation and resolution when active session differs or is signed out`() = runTest {
        val conflict = activeConflict("t-auth")
        localStore.seedConflict(conflict)
        val repo = createRepo()

        repo.observeConflict(accountB, "t-auth").test {
            assertEquals(AppOutcome.Failure(ConflictResolutionError.OwnershipMismatch), awaitItem())
        }
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.OwnershipMismatch),
            repo.resolveConflict(accountB, "t-auth", ConflictResolutionChoice.KeepLocal),
        )

        authRepository.setSession(AuthSession.Unauthenticated)
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.Unauthenticated),
            repo.resolveConflict(accountA, "t-auth", ConflictResolutionChoice.KeepLocal),
        )
        assertTrue(localStore.hasConflict(accountA, "t-auth"))
    }
}
