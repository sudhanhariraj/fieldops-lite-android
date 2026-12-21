package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.repository.ConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import javax.inject.Inject

/**
 * Validates active account ownership and edited task drafts before committing a conflict resolution
 * offline-first to Room and scheduling best-effort background sync (`FR-002`–`FR-008`).
 */
class ResolveConflictUseCase
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val taskValidator: TaskValidator,
    private val conflictResolutionRepository: ConflictResolutionRepository,
    private val syncRepository: SyncRepository,
) {
    suspend operator fun invoke(
        taskId: String,
        choice: ConflictResolutionChoice,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError> {
        val ownerScope = when (val session = authRepository.currentSession()) {
            is AuthSession.Authenticated -> OwnerScope.Account(session.account.userId)
            AuthSession.Loading,
            AuthSession.Unauthenticated,
            -> return AppOutcome.Failure(ConflictResolutionError.Unauthenticated)

            is AuthSession.SessionExpired -> return AppOutcome.Failure(ConflictResolutionError.SessionExpired)
        }

        val normalizedChoice = when (choice) {
            is ConflictResolutionChoice.ManualResolve -> {
                when (val validated = taskValidator.validateDraft(choice.draft)) {
                    is AppOutcome.Failure -> return AppOutcome.Failure(ConflictResolutionError.Validation(validated.error))
                    is AppOutcome.Success -> ConflictResolutionChoice.ManualResolve(
                        TaskDraft(
                            title = validated.value.title,
                            description = validated.value.description,
                            priority = validated.value.priority,
                            status = validated.value.status,
                            dueDate = validated.value.dueDate,
                        ),
                    )
                }
            }

            is ConflictResolutionChoice.SaveAsNewTask -> {
                when (val validated = taskValidator.validateDraft(choice.draft)) {
                    is AppOutcome.Failure -> return AppOutcome.Failure(ConflictResolutionError.Validation(validated.error))
                    is AppOutcome.Success -> ConflictResolutionChoice.SaveAsNewTask(
                        TaskDraft(
                            title = validated.value.title,
                            description = validated.value.description,
                            priority = validated.value.priority,
                            status = validated.value.status,
                            dueDate = validated.value.dueDate,
                        ),
                    )
                }
            }

            ConflictResolutionChoice.KeepLocal,
            ConflictResolutionChoice.AcceptRemote,
            ConflictResolutionChoice.AcceptDeletion,
            ConflictResolutionChoice.KeepLocalDeletion,
            -> choice
        }

        val outcome = conflictResolutionRepository.resolveConflict(
            ownerScope = ownerScope,
            taskId = taskId,
            choice = normalizedChoice,
        )
        if (outcome is AppOutcome.Success && outcome.value.queuedForSync) {
            syncRepository.scheduleBackgroundSyncIfNeeded()
        }
        return outcome
    }
}
