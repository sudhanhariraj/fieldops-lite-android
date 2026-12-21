package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes live owner-scoped synchronization status, counts, and timestamps (`FR-008`). */
class ObserveSyncSummaryUseCase
@Inject
constructor(
    private val repository: SyncRepository,
) {
    operator fun invoke(): Flow<SyncStateSummary> = repository.observeSyncSummary()
}
