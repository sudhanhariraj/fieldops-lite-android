package com.harid.fieldopslite.feature.task.data.remote

import com.google.firebase.Timestamp

/** Firestore document field names for `users/{userId}/tasks/{taskId}`. */
object RemoteTaskFields {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_TASKS = "tasks"
    const val ID = "id"
    const val OWNER_ID = "ownerId"
    const val TITLE = "title"
    const val DESCRIPTION = "description"
    const val PRIORITY = "priority"
    const val STATUS = "status"
    const val DUE_DATE = "dueDate"
    const val CREATED_AT = "createdAt"
    const val UPDATED_AT = "updatedAt"
    const val DELETED_AT = "deletedAt"
    const val REVISION = "revision"
    const val SERVER_UPDATED_AT = "serverUpdatedAt"
    const val LAST_OPERATION_ID = "lastOperationId"
}

/** Raw Firestore document representation kept strictly in the data layer (`FR-003`). */
data class RemoteTaskDto(
    val id: String?,
    val ownerId: String?,
    val title: String?,
    val description: String?,
    val priority: String?,
    val status: String?,
    val dueDate: String?,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp?,
    val deletedAt: Timestamp?,
    val revision: Long?,
    val serverUpdatedAt: Timestamp?,
    val lastOperationId: String?,
)
