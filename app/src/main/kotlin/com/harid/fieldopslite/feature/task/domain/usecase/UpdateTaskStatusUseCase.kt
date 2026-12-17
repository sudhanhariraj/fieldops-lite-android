package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import javax.inject.Inject

/** Updates only the [TaskStatus] of an active task within [OwnerScope]. */
class UpdateTaskStatusUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
        status: TaskStatus,
    ): AppOutcome<Task, TaskError> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return scopeOutcome
        }
        val validTaskId = when (val idOutcome = taskValidator.validateTaskId(taskId)) {
            is AppOutcome.Success -> idOutcome.value
            is AppOutcome.Failure -> return idOutcome
        }
        return taskRepository.updateTask(
            ownerScope = validScope,
            taskId = validTaskId,
            updatedAt = timeProvider.now(),
        ) { current ->
            current.copy(status = status)
        }
    }
}
