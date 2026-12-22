package com.harid.fieldopslite.feature.task.data.remote

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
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
import com.harid.fieldopslite.feature.task.domain.validation.RemoteTaskValidator
import javax.inject.Inject
import javax.inject.Singleton

/** Repository validating domain remote inputs/cursors before delegating to [TaskRemoteDataSource]. */
@Singleton
class FirestoreTaskRepository
@Inject
constructor(
    private val remoteDataSource: TaskRemoteDataSource,
    private val validator: RemoteTaskValidator,
    private val cursorCodec: RemoteCursorCodec,
) : TaskRemoteRepository {
    override val isConfigured: Boolean
        get() = remoteDataSource.isConfigured

    override suspend fun createTask(
        request: RemoteCreateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        val validated = when (val result = validator.validateCreateRequest(request)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        return remoteDataSource.createTask(validated)
    }

    override suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError> {
        val validOwner = when (val result = validator.validateOwnerId(ownerId)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val validTaskId = when (val result = validator.validateTaskId(taskId)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        return remoteDataSource.getTask(validOwner, validTaskId)
    }

    override suspend fun updateTask(
        request: RemoteUpdateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        val validated = when (val result = validator.validateUpdateRequest(request)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        return remoteDataSource.updateTask(validated)
    }

    override suspend fun deleteTask(
        request: RemoteDeleteTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> {
        val validated = when (val result = validator.validateDeleteRequest(request)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        return remoteDataSource.deleteTask(validated)
    }

    override suspend fun fetchChanges(
        ownerId: String,
        cursor: RemoteTaskCursor?,
        pageSize: Int,
        retentionHorizonDays: Int?,
    ): AppOutcome<RemoteChangePage, RemoteTaskError> {
        val validOwner = when (val result = validator.validateOwnerId(ownerId)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val validPageSize = when (val result = validator.validatePageSize(pageSize)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val validRetention = when (val result = validator.validateRetentionHorizonDays(retentionHorizonDays)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val decodedCursor = if (cursor != null) {
            when (val decoded = cursorCodec.decode(cursor)) {
                is AppOutcome.Success -> decoded.value
                is AppOutcome.Failure -> return decoded
            }
        } else {
            null
        }
        return remoteDataSource.fetchChanges(
            ownerId = validOwner,
            decodedCursor = decodedCursor,
            pageSize = validPageSize,
            retentionHorizonDays = validRetention,
        )
    }

    override suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String?,
        pageSize: Int,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError> {
        val validOwner = when (val result = validator.validateOwnerId(ownerId)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val validPageSize = when (val result = validator.validatePageSize(pageSize)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        val validPageToken = if (pageToken != null) {
            when (val result = validator.validateTaskId(pageToken)) {
                is AppOutcome.Success -> result.value
                is AppOutcome.Failure -> return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
            }
        } else {
            null
        }
        return remoteDataSource.fetchAllTasks(
            ownerId = validOwner,
            pageToken = validPageToken,
            pageSize = validPageSize,
        )
    }

    override suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError> {
        val validOwner = when (val result = validator.validateOwnerId(ownerId)) {
            is AppOutcome.Success -> result.value
            is AppOutcome.Failure -> return result
        }
        return remoteDataSource.deleteAllUserData(validOwner)
    }
}
