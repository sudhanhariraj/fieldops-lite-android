package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.comparison.ConflictDiffCalculator
import com.harid.fieldopslite.feature.sync.domain.model.ConflictInspection
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.repository.ConflictResolutionRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Observes a task conflict snapshot paired with its explicit field diff (`FR-001`, `FR-008`). */
class ObserveConflictUseCase
@Inject
constructor(
    private val repository: ConflictResolutionRepository,
    private val diffCalculator: ConflictDiffCalculator,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<ConflictInspection?, ConflictResolutionError>> = repository.observeConflict(ownerScope, taskId)
        .map { outcome ->
            when (outcome) {
                is AppOutcome.Failure -> outcome
                is AppOutcome.Success -> {
                    val snapshot = outcome.value
                    AppOutcome.Success(
                        snapshot?.let {
                            ConflictInspection(
                                snapshot = it,
                                diff = diffCalculator.calculate(it),
                            )
                        },
                    )
                }
            }
        }
}
