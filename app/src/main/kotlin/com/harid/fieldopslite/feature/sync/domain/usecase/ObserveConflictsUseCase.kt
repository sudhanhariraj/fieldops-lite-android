package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes durable task-level conflict snapshots for [ownerScope] (`FR-012`). */
class ObserveConflictsUseCase
@Inject
constructor(
    private val repository: SyncRepository,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
    ): Flow<AppOutcome<List<ConflictSnapshot>, SyncError>> = repository.observeConflicts(ownerScope)
}
