package com.harid.fieldopslite.feature.task.domain.repository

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

/** Pure Kotlin repository contract for owner-scoped, revision-checked remote task operations (`FR-001`–`FR-014`). */
interface TaskRemoteRepository {
    val isConfigured: Boolean

    suspend fun createTask(
        request: RemoteCreateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError>

    suspend fun updateTask(
        request: RemoteUpdateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun deleteTask(
        request: RemoteDeleteTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun fetchChanges(
        ownerId: String,
        cursor: RemoteTaskCursor?,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        retentionHorizonDays: Int? = null,
    ): AppOutcome<RemoteChangePage, RemoteTaskError>

    suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String? = null,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError>

    suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError>

    companion object {
        const val DEFAULT_PAGE_SIZE = 100
    }
}
