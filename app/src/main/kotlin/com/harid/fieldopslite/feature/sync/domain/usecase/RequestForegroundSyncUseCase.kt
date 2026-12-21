package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import javax.inject.Inject

/** Requests an immediate foreground sync via the single-flight coordinator (`FR-014`). */
class RequestForegroundSyncUseCase
@Inject
constructor(
    private val repository: SyncRepository,
) {
    suspend operator fun invoke(): AppOutcome<SyncRunOutcome, SyncError> = repository.syncNow()
}
