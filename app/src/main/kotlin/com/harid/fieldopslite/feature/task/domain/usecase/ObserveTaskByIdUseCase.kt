package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Observes a single active task by [taskId] strictly within [OwnerScope]. */
class ObserveTaskByIdUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<Task, TaskError>> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return flowOf(scopeOutcome)
        }
        val validTaskId = when (val idOutcome = taskValidator.validateTaskId(taskId)) {
            is AppOutcome.Success -> idOutcome.value
            is AppOutcome.Failure -> return flowOf(idOutcome)
        }
        return taskRepository.observeTaskById(validScope, validTaskId)
    }
}
