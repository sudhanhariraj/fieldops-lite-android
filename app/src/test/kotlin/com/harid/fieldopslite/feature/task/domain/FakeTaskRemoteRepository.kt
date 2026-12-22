package com.harid.fieldopslite.feature.task.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository

/** Pure-Kotlin test fake for [TaskRemoteRepository]. */
class FakeTaskRemoteRepository(
    override var isConfigured: Boolean = true,
) : TaskRemoteRepository {
    var nextCreateOutcome: AppOutcome<RemoteMutationOutcome, RemoteTaskError>? = null
    var nextGetOutcome: AppOutcome<RemoteTaskRecord?, RemoteTaskError>? = null
    var nextUpdateOutcome: AppOutcome<RemoteMutationOutcome, RemoteTaskError>? = null
    var nextDeleteOutcome: AppOutcome<RemoteMutationOutcome, RemoteTaskError>? = null
    var nextFetchChangesOutcome: AppOutcome<RemoteChangePage, RemoteTaskError>? = null
    var nextFetchAllOutcome: AppOutcome<RemoteSnapshotPage, RemoteTaskError>? = null
    var nextDeleteAllOutcome: AppOutcome<Unit, RemoteTaskError> = AppOutcome.Success(Unit)

    val createRequests = mutableListOf<RemoteCreateTaskRequest>()
    val updateRequests = mutableListOf<RemoteUpdateTaskRequest>()
    val deleteRequests = mutableListOf<RemoteDeleteTaskRequest>()
    val deleteAllOwners = mutableListOf<String>()
    var lastRetentionHorizonDays: Int? = null

    override suspend fun createTask(
        request: RemoteCreateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        createRequests += request
        return nextCreateOutcome ?: AppOutcome.Failure(RemoteTaskError.Unknown)
    }

    override suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError> = nextGetOutcome ?: AppOutcome.Success(null)

    override suspend fun updateTask(
        request: RemoteUpdateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        updateRequests += request
        return nextUpdateOutcome ?: AppOutcome.Failure(RemoteTaskError.Unknown)
    }

    override suspend fun deleteTask(
        request: RemoteDeleteTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        deleteRequests += request
        return nextDeleteOutcome ?: AppOutcome.Failure(RemoteTaskError.Unknown)
    }

    override suspend fun fetchChanges(
        ownerId: String,
        cursor: RemoteTaskCursor?,
        pageSize: Int,
        retentionHorizonDays: Int?,
    ): AppOutcome<RemoteChangePage, RemoteTaskError> {
        lastRetentionHorizonDays = retentionHorizonDays
        return nextFetchChangesOutcome ?: AppOutcome.Success(
            RemoteChangePage(records = emptyList(), nextCursor = cursor, hasMore = false),
        )
    }

    override suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String?,
        pageSize: Int,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError> = nextFetchAllOutcome ?: AppOutcome.Success(
        RemoteSnapshotPage(records = emptyList(), nextPageToken = null, hasMore = false),
    )

    override suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError> {
        deleteAllOwners += ownerId
        return nextDeleteAllOutcome
    }
}
