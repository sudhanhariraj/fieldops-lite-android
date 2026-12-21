package com.harid.fieldopslite.feature.task.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import java.time.Instant
import javax.inject.Inject

/** Normalized, domain-validated create payload ready for remote persistence. */
data class ValidatedRemoteCreateRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val draft: ValidatedTaskInput,
    val clientCreatedAt: Instant,
    val clientUpdatedAt: Instant,
)

/** Normalized, domain-validated update payload ready for remote persistence. */
data class ValidatedRemoteUpdateRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val expectedRevision: Long,
    val draft: ValidatedTaskInput,
    val clientUpdatedAt: Instant,
)

/** Normalized, domain-validated delete payload ready for remote tombstone persistence. */
data class ValidatedRemoteDeleteRequest(
    val ownerId: String,
    val taskId: String,
    val operationId: String,
    val expectedRevision: Long,
    val deletedAt: Instant,
)

/** Pure Kotlin validator for remote task requests, identifiers, revisions, and pagination bounds. */
class RemoteTaskValidator
@Inject
constructor(
    private val taskValidator: TaskValidator,
) {
    fun validateOwnerId(ownerId: String): AppOutcome<String, RemoteTaskError.ValidationFailed> {
        val trimmed = ownerId.trim()
        if (!isValidPathSegment(trimmed)) {
            return AppOutcome.Failure(RemoteTaskError.ValidationFailed("Invalid ownerId"))
        }
        return AppOutcome.Success(trimmed)
    }

    fun validateTaskId(taskId: String): AppOutcome<String, RemoteTaskError.ValidationFailed> {
        val trimmed = taskId.trim()
        if (!isValidPathSegment(trimmed)) {
            return AppOutcome.Failure(RemoteTaskError.ValidationFailed("Invalid taskId"))
        }
        return AppOutcome.Success(trimmed)
    }

    fun validateOperationId(operationId: String): AppOutcome<String, RemoteTaskError.ValidationFailed> {
        val trimmed = operationId.trim()
        if (trimmed.isEmpty() ||
            trimmed.length > MAX_OPERATION_ID_LENGTH ||
            trimmed.any { it.isISOControl() }
        ) {
            return AppOutcome.Failure(RemoteTaskError.ValidationFailed("Invalid operationId"))
        }
        return AppOutcome.Success(trimmed)
    }

    fun validateExpectedRevision(expectedRevision: Long): AppOutcome<Long, RemoteTaskError.ValidationFailed> {
        if (expectedRevision < 1L) {
            return AppOutcome.Failure(
                RemoteTaskError.ValidationFailed("Expected revision must be >= 1"),
            )
        }
        return AppOutcome.Success(expectedRevision)
    }

    fun validatePageSize(pageSize: Int): AppOutcome<Int, RemoteTaskError.ValidationFailed> {
        if (pageSize !in 1..MAX_PAGE_SIZE) {
            return AppOutcome.Failure(
                RemoteTaskError.ValidationFailed("Page size must be between 1 and $MAX_PAGE_SIZE"),
            )
        }
        return AppOutcome.Success(pageSize)
    }

    fun validateRetentionHorizonDays(retentionHorizonDays: Int?): AppOutcome<Int?, RemoteTaskError.ValidationFailed> {
        if (retentionHorizonDays != null && retentionHorizonDays < 1) {
            return AppOutcome.Failure(
                RemoteTaskError.ValidationFailed("Retention horizon must be >= 1 day"),
            )
        }
        return AppOutcome.Success(retentionHorizonDays)
    }

    fun validateCreateRequest(
        request: RemoteCreateTaskRequest,
    ): AppOutcome<ValidatedRemoteCreateRequest, RemoteTaskError.ValidationFailed> {
        val ownerId = when (val r = validateOwnerId(request.ownerId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val taskId = when (val r = validateTaskId(request.taskId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val operationId = when (val r = validateOperationId(request.operationId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        if (request.clientUpdatedAt.isBefore(request.clientCreatedAt)) {
            return AppOutcome.Failure(
                RemoteTaskError.ValidationFailed("clientUpdatedAt cannot precede clientCreatedAt"),
            )
        }
        val draft = when (val r = taskValidator.validateDraft(request.draft)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return AppOutcome.Failure(mapTaskValidationError(r.error))
        }
        return AppOutcome.Success(
            ValidatedRemoteCreateRequest(
                ownerId = ownerId,
                taskId = taskId,
                operationId = operationId,
                draft = draft,
                clientCreatedAt = request.clientCreatedAt,
                clientUpdatedAt = request.clientUpdatedAt,
            ),
        )
    }

    fun validateUpdateRequest(
        request: RemoteUpdateTaskRequest,
    ): AppOutcome<ValidatedRemoteUpdateRequest, RemoteTaskError.ValidationFailed> {
        val ownerId = when (val r = validateOwnerId(request.ownerId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val taskId = when (val r = validateTaskId(request.taskId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val operationId = when (val r = validateOperationId(request.operationId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val expectedRevision = when (val r = validateExpectedRevision(request.expectedRevision)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val draft = when (val r = taskValidator.validateDraft(request.draft)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return AppOutcome.Failure(mapTaskValidationError(r.error))
        }
        return AppOutcome.Success(
            ValidatedRemoteUpdateRequest(
                ownerId = ownerId,
                taskId = taskId,
                operationId = operationId,
                expectedRevision = expectedRevision,
                draft = draft,
                clientUpdatedAt = request.clientUpdatedAt,
            ),
        )
    }

    fun validateDeleteRequest(
        request: RemoteDeleteTaskRequest,
    ): AppOutcome<ValidatedRemoteDeleteRequest, RemoteTaskError.ValidationFailed> {
        val ownerId = when (val r = validateOwnerId(request.ownerId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val taskId = when (val r = validateTaskId(request.taskId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val operationId = when (val r = validateOperationId(request.operationId)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        val expectedRevision = when (val r = validateExpectedRevision(request.expectedRevision)) {
            is AppOutcome.Success -> r.value
            is AppOutcome.Failure -> return r
        }
        return AppOutcome.Success(
            ValidatedRemoteDeleteRequest(
                ownerId = ownerId,
                taskId = taskId,
                operationId = operationId,
                expectedRevision = expectedRevision,
                deletedAt = request.deletedAt,
            ),
        )
    }

    private fun isValidPathSegment(segment: String): Boolean = segment.isNotEmpty() &&
        segment != "." &&
        segment != ".." &&
        '/' !in segment &&
        segment.none { it.isISOControl() }

    private fun mapTaskValidationError(error: TaskError.Validation): RemoteTaskError.ValidationFailed {
        val message = when (error) {
            TaskError.Validation.BlankTitle -> "Title cannot be blank"
            is TaskError.Validation.TitleTooLong -> "Title exceeds ${error.maxLength} characters"
            is TaskError.Validation.DescriptionTooLong -> "Description exceeds ${error.maxLength} characters"
            is TaskError.Validation.InvalidPriority -> "Invalid priority"
            is TaskError.Validation.InvalidStatus -> "Invalid status"
            is TaskError.Validation.InvalidDueDate -> "Invalid due date"
            TaskError.Validation.InvalidOwnerScope -> "Invalid owner scope"
            TaskError.Validation.InvalidTaskId -> "Invalid taskId"
            is TaskError.Validation.InvalidRevision -> "Invalid revision"
        }
        return RemoteTaskError.ValidationFailed(message)
    }

    companion object {
        const val MAX_OPERATION_ID_LENGTH = 128
        const val MAX_PAGE_SIZE = 500
    }
}
