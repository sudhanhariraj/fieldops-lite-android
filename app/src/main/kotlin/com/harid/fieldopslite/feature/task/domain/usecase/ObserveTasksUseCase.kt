package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Observes active, filtered, and sorted tasks within [OwnerScope]. */
class ObserveTasksUseCase
@Inject
constructor(
    private val taskRepository: TaskRepository,
    private val taskValidator: TaskValidator,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
        query: TaskQuery = TaskQuery(),
    ): Flow<AppOutcome<List<Task>, TaskError>> {
        val validScope = when (val outcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> outcome.value
            is AppOutcome.Failure -> return flowOf(outcome)
        }
        return taskRepository.observeTasks(validScope, query)
    }
}
