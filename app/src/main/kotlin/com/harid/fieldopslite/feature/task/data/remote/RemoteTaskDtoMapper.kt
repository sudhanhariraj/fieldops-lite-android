package com.harid.fieldopslite.feature.task.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskRawInput
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteCreateRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteDeleteRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteUpdateRequest
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Maps Firestore snapshots/DTOs <-> [RemoteTaskRecord] and Firestore write payloads (`FR-003`). */
class RemoteTaskDtoMapper
@Inject
constructor(
    private val taskValidator: TaskValidator,
) {
    fun fromSnapshot(
        snapshot: DocumentSnapshot,
        expectedOwnerId: String,
    ): AppOutcome<RemoteTaskRecord, RemoteTaskError> {
        val dto = RemoteTaskDto(
            id = snapshot.getString(RemoteTaskFields.ID),
            ownerId = snapshot.getString(RemoteTaskFields.OWNER_ID),
            title = snapshot.getString(RemoteTaskFields.TITLE),
            description = snapshot.getString(RemoteTaskFields.DESCRIPTION),
            priority = snapshot.getString(RemoteTaskFields.PRIORITY),
            status = snapshot.getString(RemoteTaskFields.STATUS),
            dueDate = snapshot.getString(RemoteTaskFields.DUE_DATE),
            createdAt = snapshot.getTimestamp(RemoteTaskFields.CREATED_AT),
            updatedAt = snapshot.getTimestamp(RemoteTaskFields.UPDATED_AT),
            deletedAt = snapshot.getTimestamp(RemoteTaskFields.DELETED_AT),
            revision = snapshot.getLong(RemoteTaskFields.REVISION),
            serverUpdatedAt = snapshot.getTimestamp(RemoteTaskFields.SERVER_UPDATED_AT),
            lastOperationId = snapshot.getString(RemoteTaskFields.LAST_OPERATION_ID),
        )
        return toDomain(dto, expectedDocumentId = snapshot.id, expectedOwnerId = expectedOwnerId)
    }

    fun toDomain(
        dto: RemoteTaskDto,
        expectedDocumentId: String,
        expectedOwnerId: String,
    ): AppOutcome<RemoteTaskRecord, RemoteTaskError> {
        val docId = dto.id?.trim()
        val ownerId = dto.ownerId?.trim()
        val operationId = dto.lastOperationId?.trim()
        val revision = dto.revision
        val createdAt = dto.createdAt?.toInstant()
        val updatedAt = dto.updatedAt?.toInstant()
        val serverUpdatedAt = dto.serverUpdatedAt?.toInstant()

        if (docId.isNullOrEmpty() ||
            docId != expectedDocumentId ||
            ownerId.isNullOrEmpty() ||
            ownerId != expectedOwnerId ||
            operationId.isNullOrEmpty() ||
            revision == null ||
            revision < 1L ||
            createdAt == null ||
            updatedAt == null ||
            serverUpdatedAt == null
        ) {
            return AppOutcome.Failure(RemoteTaskError.InvalidRemoteData(expectedDocumentId))
        }

        val validatedInput = taskValidator.validateRawInput(
            TaskRawInput(
                title = dto.title.orEmpty(),
                description = dto.description.orEmpty(),
                priority = dto.priority.orEmpty(),
                status = dto.status.orEmpty(),
                dueDate = dto.dueDate,
            ),
        )
        val validDraft = when (validatedInput) {
            is AppOutcome.Success -> validatedInput.value
            is AppOutcome.Failure -> {
                return AppOutcome.Failure(RemoteTaskError.InvalidRemoteData(expectedDocumentId))
            }
        }

        return AppOutcome.Success(
            RemoteTaskRecord(
                task = Task(
                    id = docId,
                    ownerScope = OwnerScope.Account(ownerId),
                    title = validDraft.title,
                    description = validDraft.description,
                    priority = validDraft.priority,
                    status = validDraft.status,
                    dueDate = validDraft.dueDate,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                    deletedAt = dto.deletedAt?.toInstant(),
                    revision = revision,
                ),
                serverUpdatedAt = serverUpdatedAt,
                lastOperationId = operationId,
            ),
        )
    }

    fun toCreatePayload(request: ValidatedRemoteCreateRequest): Map<String, Any?> = mapOf(
        RemoteTaskFields.ID to request.taskId,
        RemoteTaskFields.OWNER_ID to request.ownerId,
        RemoteTaskFields.TITLE to request.draft.title,
        RemoteTaskFields.DESCRIPTION to request.draft.description,
        RemoteTaskFields.PRIORITY to request.draft.priority.name,
        RemoteTaskFields.STATUS to request.draft.status.name,
        RemoteTaskFields.DUE_DATE to request.draft.dueDate?.format(DateTimeFormatter.ISO_LOCAL_DATE),
        RemoteTaskFields.CREATED_AT to request.clientCreatedAt.toFirestoreTimestamp(),
        RemoteTaskFields.UPDATED_AT to request.clientUpdatedAt.toFirestoreTimestamp(),
        RemoteTaskFields.DELETED_AT to null,
        RemoteTaskFields.REVISION to 1L,
        RemoteTaskFields.SERVER_UPDATED_AT to FieldValue.serverTimestamp(),
        RemoteTaskFields.LAST_OPERATION_ID to request.operationId,
    )

    fun toUpdatePayload(
        request: ValidatedRemoteUpdateRequest,
        nextRevision: Long,
    ): Map<String, Any?> = mapOf(
        RemoteTaskFields.TITLE to request.draft.title,
        RemoteTaskFields.DESCRIPTION to request.draft.description,
        RemoteTaskFields.PRIORITY to request.draft.priority.name,
        RemoteTaskFields.STATUS to request.draft.status.name,
        RemoteTaskFields.DUE_DATE to request.draft.dueDate?.format(DateTimeFormatter.ISO_LOCAL_DATE),
        RemoteTaskFields.UPDATED_AT to request.clientUpdatedAt.toFirestoreTimestamp(),
        RemoteTaskFields.REVISION to nextRevision,
        RemoteTaskFields.SERVER_UPDATED_AT to FieldValue.serverTimestamp(),
        RemoteTaskFields.LAST_OPERATION_ID to request.operationId,
    )

    fun toDeletePayload(
        request: ValidatedRemoteDeleteRequest,
        nextRevision: Long,
    ): Map<String, Any?> = mapOf(
        RemoteTaskFields.UPDATED_AT to request.deletedAt.toFirestoreTimestamp(),
        RemoteTaskFields.DELETED_AT to request.deletedAt.toFirestoreTimestamp(),
        RemoteTaskFields.REVISION to nextRevision,
        RemoteTaskFields.SERVER_UPDATED_AT to FieldValue.serverTimestamp(),
        RemoteTaskFields.LAST_OPERATION_ID to request.operationId,
    )

    private fun Instant.toFirestoreTimestamp(): Timestamp = Timestamp(epochSecond, nano)
}
