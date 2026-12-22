package com.harid.fieldopslite.feature.task.data.remote

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.codec.DecodedRemoteCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteCreateRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteDeleteRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteUpdateRequest

/** Data-layer remote storage boundary keeping Firestore SDK types out of domain/presentation. */
interface TaskRemoteDataSource {
    val isConfigured: Boolean

    suspend fun createTask(
        request: ValidatedRemoteCreateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError>

    suspend fun updateTask(
        request: ValidatedRemoteUpdateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun deleteTask(
        request: ValidatedRemoteDeleteRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError>

    suspend fun fetchChanges(
        ownerId: String,
        decodedCursor: DecodedRemoteCursor?,
        pageSize: Int,
        retentionHorizonDays: Int?,
    ): AppOutcome<RemoteChangePage, RemoteTaskError>

    suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String?,
        pageSize: Int,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError>

    suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError>
}
