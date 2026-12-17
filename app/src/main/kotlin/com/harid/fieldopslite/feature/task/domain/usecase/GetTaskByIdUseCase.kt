package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import javax.inject.Inject

/** Reads a single active task once within [OwnerScope]. */
class GetTaskByIdUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
) {
    suspend operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
    ): AppOutcome<Task, TaskError> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return scopeOutcome
        }
        val validTaskId = when (val idOutcome = taskValidator.validateTaskId(taskId)) {
            is AppOutcome.Success -> idOutcome.value
            is AppOutcome.Failure -> return idOutcome
        }
        return taskRepository.getTaskById(validScope, validTaskId)
    }
}
