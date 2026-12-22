package com.harid.fieldopslite.feature.task.data.remote

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.RemoteTaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class FirestoreTaskRepositoryTest {
    private val initialTime = Instant.parse("2026-12-21T10:00:00Z")
    private val timeProvider = FakeTimeProvider(initialTime)
    private val cursorCodec = RemoteCursorCodec()
    private val dataSource = InMemoryTaskRemoteDataSource(
        isConfigured = true,
        authenticatedUserId = "user-a",
        timeProvider = timeProvider,
        cursorCodec = cursorCodec,
    )
    private val repository = FirestoreTaskRepository(
        remoteDataSource = dataSource,
        validator = RemoteTaskValidator(TaskValidator()),
        cursorCodec = cursorCodec,
    )

    @Test
    fun `FR-001 FR-004 FR-006 US1 creates, reads, updates with revision increment, and enforces owner isolation`() = runTest {
        val createResult = repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-1",
                draft = TaskDraft(title = "Initial title", priority = TaskPriority.MEDIUM),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        assertTrue(createResult is AppOutcome.Success<*>)
        val committed = createResult.requireSuccess() as RemoteMutationOutcome.Committed
        assertEquals(1L, committed.record.task.revision)

        timeProvider.advanceBySeconds(5)
        val updateResult = repository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-2",
                expectedRevision = 1L,
                draft = TaskDraft(title = "Updated title", status = TaskStatus.IN_PROGRESS),
                clientUpdatedAt = timeProvider.now(),
            ),
        )
        val updated = updateResult.requireSuccess() as RemoteMutationOutcome.Committed
        assertEquals(2L, updated.record.task.revision)
        assertEquals("Updated title", updated.record.task.title)

        // Cross-owner read is denied cleanly
        val crossOwnerGet = repository.getTask("user-b", "t-1")
        assertEquals(AppOutcome.Failure(RemoteTaskError.PermissionDenied), crossOwnerGet)
    }

    @Test
    fun `FR-005 FR-007 FR-014 US2 SC-002 stale revision returns Conflict without overwrite and same operationId is idempotent`() = runTest {
        repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-1",
                draft = TaskDraft(title = "Base"),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        // Duplicate create with same operationId -> idempotent Committed
        val retryCreate = repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-1",
                draft = TaskDraft(title = "Base"),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        assertTrue(retryCreate.requireSuccess() is RemoteMutationOutcome.Committed)

        // Duplicate create with different operationId -> Conflict
        val dupCreate = repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-other",
                draft = TaskDraft(title = "Other"),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        assertTrue(dupCreate.requireSuccess() is RemoteMutationOutcome.Conflict)

        // Commit rev 2
        timeProvider.advanceBySeconds(10)
        repository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-2",
                expectedRevision = 1L,
                draft = TaskDraft(title = "Competing rev 2"),
                clientUpdatedAt = timeProvider.now(),
            ),
        )

        // Stale update based on rev 1 -> Conflict carrying rev 2 without mutating remote
        val staleUpdate = repository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-3",
                expectedRevision = 1L,
                draft = TaskDraft(title = "Stale overwrite attempt"),
                clientUpdatedAt = timeProvider.now(),
            ),
        )
        val conflict = staleUpdate.requireSuccess() as RemoteMutationOutcome.Conflict
        assertEquals(2L, conflict.remoteRecord.task.revision)
        assertEquals("Competing rev 2", conflict.remoteRecord.task.title)

        // Retry op-2 after network drop -> idempotent Committed at rev 2 (never increments to 3)
        val idempotentUpdateRetry = repository.updateTask(
            RemoteUpdateTaskRequest(
                ownerId = "user-a",
                taskId = "t-1",
                operationId = "op-2",
                expectedRevision = 1L,
                draft = TaskDraft(title = "Competing rev 2"),
                clientUpdatedAt = timeProvider.now(),
            ),
        )
        val retried = idempotentUpdateRetry.requireSuccess() as RemoteMutationOutcome.Committed
        assertEquals(2L, retried.record.task.revision)
    }

    @Test
    fun `FR-013 US1 SC-001 composite cursor pagination skips zero records when multiple tasks share identical serverUpdatedAt`() = runTest {
        // Create 5 tasks at the exact same serverUpdatedAt instant!
        listOf("task-e", "task-b", "task-d", "task-a", "task-c").forEachIndexed { idx, id ->
            repository.createTask(
                RemoteCreateTaskRequest(
                    ownerId = "user-a",
                    taskId = id,
                    operationId = "op-$idx",
                    draft = TaskDraft(title = "Title $id"),
                    clientCreatedAt = initialTime,
                    clientUpdatedAt = initialTime,
                ),
            )
        }

        val collectedIds = mutableListOf<String>()
        var cursor: RemoteTaskCursor? = null
        do {
            val pageResult = repository.fetchChanges(
                ownerId = "user-a",
                cursor = cursor,
                pageSize = 2,
            )
            val page = pageResult.requireSuccess()
            collectedIds += page.records.map { it.task.id }
            cursor = page.nextCursor
        } while (page.hasMore)

        assertEquals(listOf("task-a", "task-b", "task-c", "task-d", "task-e"), collectedIds)
    }

    @Test
    fun `FR-012 SC-006 deletion-recovery preserves permanent tombstones across arbitrary offline intervals and triggers full resync when optional TTL horizon is exceeded`() = runTest {
        repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-keep",
                operationId = "op-k",
                draft = TaskDraft(title = "Keep me"),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )
        repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-del",
                operationId = "op-d1",
                draft = TaskDraft(title = "Delete me"),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        )

        // Sync cursor at T0
        val initialPage = repository.fetchChanges("user-a", cursor = null, pageSize = 10).requireSuccess()
        val cursorAtT0 = initialPage.nextCursor
        assertNotNull(cursorAtT0)

        // Advance 5 days and tombstone-delete t-del (never hard deleted)
        timeProvider.setNow(initialTime.plus(Duration.ofDays(5)))
        val delOutcome = repository.deleteTask(
            RemoteDeleteTaskRequest(
                ownerId = "user-a",
                taskId = "t-del",
                operationId = "op-d2",
                expectedRevision = 1L,
                deletedAt = timeProvider.now(),
            ),
        )
        val deletedRecord = (delOutcome.requireSuccess() as RemoteMutationOutcome.Committed).record
        assertNotNull(deletedRecord.task.deletedAt)
        assertEquals(2L, deletedRecord.task.revision)
        assertEquals(2, dataSource.rawCount("user-a"))

        // Device returns after 60 days offline:
        timeProvider.setNow(initialTime.plus(Duration.ofDays(60)))

        // 1. Default permanent tombstone retention returns tombstone cleanly after 60 days!
        val permanentDelta = repository.fetchChanges("user-a", cursor = cursorAtT0, retentionHorizonDays = null).requireSuccess()
        assertFalse(permanentDelta.requiresFullResync)
        assertEquals(listOf("t-del"), permanentDelta.records.map { it.task.id })
        assertNotNull(permanentDelta.records.single().task.deletedAt)

        // 2. If optional 30-day TTL horizon is configured, stale cursor (>30 days old) signals full resync
        //    so client calls fetchAllTasks instead of missing tombstones and resurrecting stale data!
        val ttlDelta = repository.fetchChanges("user-a", cursor = cursorAtT0, retentionHorizonDays = 30).requireSuccess()
        assertTrue(ttlDelta.requiresFullResync)
        assertTrue(ttlDelta.records.isEmpty())

        val recoveredRecords = mutableListOf<RemoteTaskRecord>()
        var token: String? = null
        do {
            val snap = repository.fetchAllTasks("user-a", pageToken = token, pageSize = 1).requireSuccess()
            recoveredRecords += snap.records
            token = snap.nextPageToken
        } while (snap.hasMore)

        assertEquals(listOf("t-del", "t-keep"), recoveredRecords.map { it.task.id })
        assertNotNull(recoveredRecords.first { it.task.id == "t-del" }.task.deletedAt)
        assertNull(recoveredRecords.first { it.task.id == "t-keep" }.task.deletedAt)
    }

    @Test
    fun `FR-011 FR-013 US3 SC-005 returns FirebaseNotConfigured when unconfigured and rejects invalid cursors`() = runTest {
        assertEquals(
            AppOutcome.Failure(RemoteTaskError.InvalidCursor),
            repository.fetchChanges("user-a", cursor = RemoteTaskCursor("corrupt-cursor")),
        )

        dataSource.isConfigured = false
        assertFalse(repository.isConfigured)
        assertEquals(
            AppOutcome.Failure(RemoteTaskError.FirebaseNotConfigured),
            repository.getTask("user-a", "t-1"),
        )
        assertEquals(
            AppOutcome.Failure(RemoteTaskError.FirebaseNotConfigured),
            repository.fetchChanges("user-a", cursor = null),
        )
    }

    @Test
    fun `FR-003 FR-005 FR-006 deleteAllUserData erases only owner tasks and fails safely if unconfigured`() = runTest {
        repository.createTask(
            RemoteCreateTaskRequest(
                ownerId = "user-a",
                taskId = "t-a1",
                operationId = "op-a1",
                draft = TaskDraft(title = "Task A1", priority = TaskPriority.MEDIUM),
                clientCreatedAt = initialTime,
                clientUpdatedAt = initialTime,
            ),
        ).requireSuccess()
        dataSource.seedRecord(
            RemoteTaskRecord(
                task = com.harid.fieldopslite.feature.task.domain.model.Task(
                    id = "t-b1",
                    ownerScope = com.harid.fieldopslite.feature.task.domain.model.OwnerScope.Account("user-b"),
                    title = "Task B1",
                    description = "",
                    priority = TaskPriority.LOW,
                    status = TaskStatus.TODO,
                    dueDate = null,
                    createdAt = initialTime,
                    updatedAt = initialTime,
                    deletedAt = null,
                    revision = 1L,
                ),
                serverUpdatedAt = initialTime,
                lastOperationId = "op-b1",
            ),
        )

        assertEquals(AppOutcome.Success(Unit), repository.deleteAllUserData("user-a"))
        assertEquals(0, dataSource.rawCount("user-a"))
        assertEquals(1, dataSource.rawCount("user-b"))

        dataSource.isConfigured = false
        assertEquals(
            AppOutcome.Failure(RemoteTaskError.FirebaseNotConfigured),
            repository.deleteAllUserData("user-a"),
        )
    }

    private fun <T, E> AppOutcome<T, E>.requireSuccess(): T = (this as AppOutcome.Success<T>).value
}
