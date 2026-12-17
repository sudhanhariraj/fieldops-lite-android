package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Observes ordered pending synchronization changes strictly within [OwnerScope]. */
class ObservePendingChangesUseCase
@Inject
constructor(
    private val outboxRepository: TaskOutboxRepository,
    private val taskValidator: TaskValidator,
) {
    operator fun invoke(ownerScope: OwnerScope): Flow<AppOutcome<List<PendingChange>, TaskError>> {
        val validScope = when (val scopeOutcome = taskValidator.validateOwnerScope(ownerScope)) {
            is AppOutcome.Success -> scopeOutcome.value
            is AppOutcome.Failure -> return flowOf(scopeOutcome)
        }
        return outboxRepository.observePendingChanges(validScope)
    }
}
