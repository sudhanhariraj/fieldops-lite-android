package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.FakeTaskRemoteRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class RemoteTaskUseCasesTest {
    private val repository = FakeTaskRemoteRepository()
    private val now = Instant.parse("2026-12-21T10:00:00Z")
    private val sampleRecord = RemoteTaskRecord(
        task = Task(
            id = "task-1",
            ownerScope = OwnerScope.Account("uid-1"),
            title = "Inspect valve",
            description = "",
            priority = TaskPriority.MEDIUM,
            status = TaskStatus.TODO,
            dueDate = null,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            revision = 1L,
        ),
        serverUpdatedAt = now,
        lastOperationId = "op-1",
    )

    @Test
    fun `FR-001 FR-002 US1 create and get remote task delegate cleanly`() = runTest {
        val createUseCase = CreateRemoteTaskUseCase(repository)
        val getUseCase = GetRemoteTaskUseCase(repository)

        val expected = AppOutcome.Success(RemoteMutationOutcome.Committed(sampleRecord))
        repository.nextCreateOutcome = expected
        repository.nextGetOutcome = AppOutcome.Success(sampleRecord)

        val req = RemoteCreateTaskRequest(
            ownerId = "uid-1",
            taskId = "task-1",
            operationId = "op-1",
            draft = TaskDraft(title = "Inspect valve"),
            clientCreatedAt = now,
            clientUpdatedAt = now,
        )

        assertEquals(expected, createUseCase(req))
        assertEquals(AppOutcome.Success(sampleRecord), getUseCase("uid-1", "task-1"))
    }

    @Test
    fun `FR-005 FR-007 FR-012 US2 update and tombstone delete return repository mutation outcome`() = runTest {
        val updateUseCase = UpdateRemoteTaskUseCase(repository)
        val deleteUseCase = DeleteRemoteTaskUseCase(repository)

        val conflict = AppOutcome.Success(RemoteMutationOutcome.Conflict(sampleRecord))
        repository.nextUpdateOutcome = conflict
        val deletedRecord = sampleRecord.copy(
            task = sampleRecord.task.copy(deletedAt = now.plusSeconds(10), revision = 2L),
            lastOperationId = "op-3",
        )
        val committedDelete = AppOutcome.Success(RemoteMutationOutcome.Committed(deletedRecord))
        repository.nextDeleteOutcome = committedDelete

        val updateResult = updateUseCase(
            RemoteUpdateTaskRequest(
                ownerId = "uid-1",
                taskId = "task-1",
                operationId = "op-2",
                expectedRevision = 1L,
                draft = TaskDraft(title = "Updated"),
                clientUpdatedAt = now.plusSeconds(5),
            ),
        )
        val deleteResult = deleteUseCase(
            RemoteDeleteTaskRequest(
                ownerId = "uid-1",
                taskId = "task-1",
                operationId = "op-3",
                expectedRevision = 1L,
                deletedAt = now.plusSeconds(10),
            ),
        )

        assertEquals(conflict, updateResult)
        assertEquals(committedDelete, deleteResult)
    }

    @Test
    fun `FR-002 FR-012 FR-013 US1 fetch changes and full snapshot recovery forward parameters`() = runTest {
        val fetchChangesUseCase = FetchRemoteTaskChangesUseCase(repository)
        val fetchAllUseCase = FetchAllRemoteTasksUseCase(repository)

        val cursor = RemoteTaskCursor("v1:100:0:dGFzay0x")
        val changePage = RemoteChangePage(
            records = listOf(sampleRecord),
            nextCursor = cursor,
            hasMore = false,
            requiresFullResync = true,
        )
        val snapshotPage = RemoteSnapshotPage(
            records = listOf(sampleRecord),
            nextPageToken = null,
            hasMore = false,
        )
        repository.nextFetchChangesOutcome = AppOutcome.Success(changePage)
        repository.nextFetchAllOutcome = AppOutcome.Success(snapshotPage)

        assertEquals(
            AppOutcome.Success(changePage),
            fetchChangesUseCase(
                ownerId = "uid-1",
                cursor = cursor,
                pageSize = 50,
                retentionHorizonDays = 30,
            ),
        )
        assertEquals(30, repository.lastRetentionHorizonDays)
        assertEquals(
            AppOutcome.Success(snapshotPage),
            fetchAllUseCase(ownerId = "uid-1", pageToken = null, pageSize = 50),
        )
    }
}
