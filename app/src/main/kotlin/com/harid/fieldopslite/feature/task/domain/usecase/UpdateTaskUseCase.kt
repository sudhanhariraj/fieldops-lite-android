package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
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

/** Validates and updates an existing active task offline within [OwnerScope]. */
class UpdateTaskUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
        draft: TaskDraft,
    ): AppOutcome<Task, TaskError> = persistValidated(
        ownerScope = ownerScope,
        taskId = taskId,
        validationResult = taskValidator.validateDraft(draft),
    )

    suspend operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
        rawInput: TaskRawInput,
    ): AppOutcome<Task, TaskError> = persistValidated(
        ownerScope = ownerScope,
        taskId = taskId,
        validationResult = taskValidator.validateRawInput(rawInput),
    )

    private suspend fun persistValidated(
        ownerScope: OwnerScope,
        taskId: String,
        validationResult: AppOutcome<ValidatedTaskInput, TaskError.Validation>,
    ): AppOutcome<Task, TaskError> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return scopeOutcome
        }
        val validTaskId = when (val idOutcome = taskValidator.validateTaskId(taskId)) {
            is AppOutcome.Success -> idOutcome.value
            is AppOutcome.Failure -> return idOutcome
        }
        val validInput = when (validationResult) {
            is AppOutcome.Success -> validationResult.value
            is AppOutcome.Failure -> return validationResult
        }
        val now = timeProvider.now()
        return taskRepository.updateTask(
            ownerScope = validScope,
            taskId = validTaskId,
            updatedAt = now,
        ) { current ->
            current.copy(
                title = validInput.title,
                description = validInput.description,
                priority = validInput.priority,
                status = validInput.status,
                dueDate = validInput.dueDate,
            )
        }
    }
}
