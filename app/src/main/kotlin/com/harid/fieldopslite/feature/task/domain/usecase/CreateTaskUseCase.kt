package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskRawInput
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedTaskInput
import javax.inject.Inject

/** Validates and persists a new task offline within [OwnerScope]. */
class CreateTaskUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
    private val timeProvider: TimeProvider,
    private val idGenerator: IdGenerator,
) {
    suspend operator fun invoke(
        ownerScope: OwnerScope,
        draft: TaskDraft,
    ): AppOutcome<Task, TaskError> = persistValidated(
        ownerScope = ownerScope,
        validationResult = taskValidator.validateDraft(draft),
    )

    suspend operator fun invoke(
        ownerScope: OwnerScope,
        rawInput: TaskRawInput,
    ): AppOutcome<Task, TaskError> = persistValidated(
        ownerScope = ownerScope,
        validationResult = taskValidator.validateRawInput(rawInput),
    )

    private suspend fun persistValidated(
        ownerScope: OwnerScope,
        validationResult: AppOutcome<ValidatedTaskInput, TaskError.Validation>,
    ): AppOutcome<Task, TaskError> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return scopeOutcome
        }
        val validInput = when (validationResult) {
            is AppOutcome.Success -> validationResult.value
            is AppOutcome.Failure -> return validationResult
        }
        val now = timeProvider.now()
        val task = Task(
            id = idGenerator.newId(),
            ownerScope = validScope,
            title = validInput.title,
            description = validInput.description,
            priority = validInput.priority,
            status = validInput.status,
            dueDate = validInput.dueDate,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            revision = 0L,
        )
        return taskRepository.createTask(validScope, task)
    }
}
