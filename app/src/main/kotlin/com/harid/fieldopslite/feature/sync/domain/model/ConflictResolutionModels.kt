package com.harid.fieldopslite.feature.sync.domain.model

import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError

/** User-visible and lifecycle fields compared when inspecting a [ConflictSnapshot] (`FR-001`). */
enum class ConflictField {
    TITLE,
    DESCRIPTION,
    PRIORITY,
    STATUS,
    DUE_DATE,
    DELETION_STATE,
}

/** High-level deletion posture of a conflict (`FR-001`, `FR-002`, `FR-004`). */
enum class ConflictDeletionPosture {
    ACTIVE_BOTH,
    REMOTE_DELETED,
    LOCAL_DELETED,
    BOTH_DELETED,
}

/** Explicit field-level comparison between local and remote conflict snapshots (`FR-001`). */
data class ConflictDiff(
    val posture: ConflictDeletionPosture,
    val differingFields: Set<ConflictField>,
) {
    val hasFieldDifferences: Boolean
        get() = differingFields.isNotEmpty()
}

/** Domain inspection bundle combining the raw [ConflictSnapshot] and computed [ConflictDiff]. */
data class ConflictInspection(
    val snapshot: ConflictSnapshot,
    val diff: ConflictDiff,
)

/** Explicit user resolution decisions (`FR-002`–`FR-005`). */
sealed interface ConflictResolutionChoice {
    data object KeepLocal : ConflictResolutionChoice

    data object AcceptRemote : ConflictResolutionChoice

    data class ManualResolve(val draft: TaskDraft) : ConflictResolutionChoice

    data object AcceptDeletion : ConflictResolutionChoice

    data class SaveAsNewTask(val draft: TaskDraft) : ConflictResolutionChoice

    data object KeepLocalDeletion : ConflictResolutionChoice
}

/** Result of atomically committing a conflict resolution (`FR-003`, `FR-004`). */
data class ConflictResolutionResult(
    val resolvedTaskId: String,
    val createdNewTaskId: String? = null,
    val queuedForSync: Boolean,
)

/** Pure-Kotlin failure states during conflict inspection or resolution (`FR-008`). */
sealed interface ConflictResolutionError {
    data object ConflictNotFound : ConflictResolutionError

    data object Unauthenticated : ConflictResolutionError

    data object SessionExpired : ConflictResolutionError

    data object OwnershipMismatch : ConflictResolutionError

    data class InvalidChoiceForPosture(val posture: ConflictDeletionPosture) : ConflictResolutionError

    data class Validation(val error: TaskError.Validation) : ConflictResolutionError

    data object StorageFailure : ConflictResolutionError
}
