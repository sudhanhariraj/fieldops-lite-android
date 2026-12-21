package com.harid.fieldopslite.feature.sync.data.local

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import java.time.Instant

internal data class PlannedConflictMutation(
    val originalTaskToPersist: Task,
    val additionalNewTask: Task?,
    val pendingChangeToUpsert: PendingChange?,
    val result: ConflictResolutionResult,
)

/** Shared deterministic planner guaranteeing identical conflict resolution semantics in Room and fakes. */
internal object ConflictResolutionPlanner {
    fun plan(
        conflict: ConflictSnapshot,
        choice: ConflictResolutionChoice,
        newOperationId: String,
        newTaskId: String,
        nextSequenceNumber: Long,
        now: Instant,
    ): AppOutcome<PlannedConflictMutation, ConflictResolutionError> {
        val local = conflict.localTask
        val remote = conflict.remoteRecord.task
        val posture = when {
            local.deletedAt == null && remote.deletedAt == null -> ConflictDeletionPosture.ACTIVE_BOTH
            local.deletedAt == null && remote.deletedAt != null -> ConflictDeletionPosture.REMOTE_DELETED
            local.deletedAt != null && remote.deletedAt == null -> ConflictDeletionPosture.LOCAL_DELETED
            else -> ConflictDeletionPosture.BOTH_DELETED
        }

        return when (posture) {
            ConflictDeletionPosture.ACTIVE_BOTH -> when (choice) {
                ConflictResolutionChoice.KeepLocal -> queueAnchoredUpdate(
                    conflict = conflict,
                    draft = TaskDraft(
                        title = local.title,
                        description = local.description,
                        priority = local.priority,
                        status = local.status,
                        dueDate = local.dueDate,
                    ),
                    newOperationId = newOperationId,
                    nextSequenceNumber = nextSequenceNumber,
                    now = now,
                )

                is ConflictResolutionChoice.ManualResolve -> queueAnchoredUpdate(
                    conflict = conflict,
                    draft = choice.draft,
                    newOperationId = newOperationId,
                    nextSequenceNumber = nextSequenceNumber,
                    now = now,
                )

                ConflictResolutionChoice.AcceptRemote -> applyRemoteDirectly(conflict)

                ConflictResolutionChoice.AcceptDeletion,
                is ConflictResolutionChoice.SaveAsNewTask,
                ConflictResolutionChoice.KeepLocalDeletion,
                -> AppOutcome.Failure(ConflictResolutionError.InvalidChoiceForPosture(posture))
            }

            ConflictDeletionPosture.REMOTE_DELETED -> when (choice) {
                ConflictResolutionChoice.AcceptDeletion -> applyRemoteDirectly(conflict)

                is ConflictResolutionChoice.SaveAsNewTask -> {
                    val freshTask = Task(
                        id = newTaskId,
                        ownerScope = conflict.ownerScope,
                        title = choice.draft.title,
                        description = choice.draft.description,
                        priority = choice.draft.priority,
                        status = choice.draft.status,
                        dueDate = choice.draft.dueDate,
                        createdAt = now,
                        updatedAt = now,
                        deletedAt = null,
                        revision = 0L,
                    )
                    val createOp = PendingChange(
                        operationId = newOperationId,
                        ownerScope = conflict.ownerScope,
                        taskId = newTaskId,
                        operationType = PendingOperationType.CREATE,
                        baseRevision = 0L,
                        sequenceNumber = nextSequenceNumber,
                        title = freshTask.title,
                        description = freshTask.description,
                        priority = freshTask.priority,
                        status = freshTask.status,
                        dueDate = freshTask.dueDate,
                        deletedAt = null,
                        createdAt = now,
                        updatedAt = now,
                        attemptCount = 0,
                        syncStatus = PendingChangeStatus.PENDING,
                    )
                    AppOutcome.Success(
                        PlannedConflictMutation(
                            originalTaskToPersist = remote,
                            additionalNewTask = freshTask,
                            pendingChangeToUpsert = createOp,
                            result = ConflictResolutionResult(
                                resolvedTaskId = conflict.taskId,
                                createdNewTaskId = newTaskId,
                                queuedForSync = true,
                            ),
                        ),
                    )
                }

                ConflictResolutionChoice.KeepLocal,
                ConflictResolutionChoice.AcceptRemote,
                is ConflictResolutionChoice.ManualResolve,
                ConflictResolutionChoice.KeepLocalDeletion,
                -> AppOutcome.Failure(ConflictResolutionError.InvalidChoiceForPosture(posture))
            }

            ConflictDeletionPosture.LOCAL_DELETED -> when (choice) {
                ConflictResolutionChoice.KeepLocalDeletion -> {
                    val deletedAt = local.deletedAt ?: now
                    val tombstoned = local.copy(
                        deletedAt = deletedAt,
                        updatedAt = now,
                        revision = remote.revision,
                    )
                    val deleteOp = PendingChange(
                        operationId = newOperationId,
                        ownerScope = conflict.ownerScope,
                        taskId = conflict.taskId,
                        operationType = PendingOperationType.DELETE,
                        baseRevision = remote.revision,
                        sequenceNumber = nextSequenceNumber,
                        title = null,
                        description = null,
                        priority = null,
                        status = null,
                        dueDate = null,
                        deletedAt = deletedAt,
                        createdAt = local.createdAt,
                        updatedAt = now,
                        attemptCount = 0,
                        syncStatus = PendingChangeStatus.PENDING,
                    )
                    AppOutcome.Success(
                        PlannedConflictMutation(
                            originalTaskToPersist = tombstoned,
                            additionalNewTask = null,
                            pendingChangeToUpsert = deleteOp,
                            result = ConflictResolutionResult(
                                resolvedTaskId = conflict.taskId,
                                createdNewTaskId = null,
                                queuedForSync = true,
                            ),
                        ),
                    )
                }

                ConflictResolutionChoice.AcceptRemote -> applyRemoteDirectly(conflict)

                ConflictResolutionChoice.KeepLocal,
                is ConflictResolutionChoice.ManualResolve,
                ConflictResolutionChoice.AcceptDeletion,
                is ConflictResolutionChoice.SaveAsNewTask,
                -> AppOutcome.Failure(ConflictResolutionError.InvalidChoiceForPosture(posture))
            }

            ConflictDeletionPosture.BOTH_DELETED -> when (choice) {
                ConflictResolutionChoice.AcceptDeletion -> applyRemoteDirectly(conflict)

                else -> AppOutcome.Failure(ConflictResolutionError.InvalidChoiceForPosture(posture))
            }
        }
    }

    private fun queueAnchoredUpdate(
        conflict: ConflictSnapshot,
        draft: TaskDraft,
        newOperationId: String,
        nextSequenceNumber: Long,
        now: Instant,
    ): AppOutcome<PlannedConflictMutation, ConflictResolutionError> {
        val remote = conflict.remoteRecord.task
        val updatedTask = conflict.localTask.copy(
            title = draft.title,
            description = draft.description,
            priority = draft.priority,
            status = draft.status,
            dueDate = draft.dueDate,
            updatedAt = now,
            deletedAt = null,
            revision = remote.revision,
        )
        val updateOp = PendingChange(
            operationId = newOperationId,
            ownerScope = conflict.ownerScope,
            taskId = conflict.taskId,
            operationType = PendingOperationType.UPDATE,
            baseRevision = remote.revision,
            sequenceNumber = nextSequenceNumber,
            title = draft.title,
            description = draft.description,
            priority = draft.priority,
            status = draft.status,
            dueDate = draft.dueDate,
            deletedAt = null,
            createdAt = conflict.localTask.createdAt,
            updatedAt = now,
            attemptCount = 0,
            syncStatus = PendingChangeStatus.PENDING,
        )
        return AppOutcome.Success(
            PlannedConflictMutation(
                originalTaskToPersist = updatedTask,
                additionalNewTask = null,
                pendingChangeToUpsert = updateOp,
                result = ConflictResolutionResult(
                    resolvedTaskId = conflict.taskId,
                    createdNewTaskId = null,
                    queuedForSync = true,
                ),
            ),
        )
    }

    private fun applyRemoteDirectly(
        conflict: ConflictSnapshot,
    ): AppOutcome<PlannedConflictMutation, ConflictResolutionError> = AppOutcome.Success(
        PlannedConflictMutation(
            originalTaskToPersist = conflict.remoteRecord.task,
            additionalNewTask = null,
            pendingChangeToUpsert = null,
            result = ConflictResolutionResult(
                resolvedTaskId = conflict.taskId,
                createdNewTaskId = null,
                queuedForSync = false,
            ),
        ),
    )
}
