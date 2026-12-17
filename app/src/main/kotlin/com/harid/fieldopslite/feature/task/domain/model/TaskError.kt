package com.harid.fieldopslite.feature.task.domain.model

/**
 * Pure Kotlin domain error hierarchy for task validation and persistence outcomes.
 * Never wraps or exposes storage framework exceptions (`SQLiteException`, etc.).
 */
sealed interface TaskError {
    /** Input validation failures rejected in the domain layer before persistence. */
    sealed interface Validation : TaskError {
        data object BlankTitle : Validation

        data class TitleTooLong(val maxLength: Int, val actualLength: Int) : Validation

        data class DescriptionTooLong(val maxLength: Int, val actualLength: Int) : Validation

        data class InvalidPriority(val rawValue: String) : Validation

        data class InvalidStatus(val rawValue: String) : Validation

        data class InvalidDueDate(val rawValue: String) : Validation

        data object InvalidOwnerScope : Validation

        data object InvalidTaskId : Validation

        data class InvalidRevision(val revision: Long) : Validation
    }

    /** Target active task does not exist (or was already deleted) in the requested [OwnerScope]. */
    data class NotFound(val taskId: String) : TaskError

    /** Expected persistence failure mapped from storage errors without leaking details. */
    data object StorageFailure : TaskError
}
