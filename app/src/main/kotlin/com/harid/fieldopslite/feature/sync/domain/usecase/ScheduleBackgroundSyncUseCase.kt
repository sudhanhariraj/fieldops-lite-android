package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import javax.inject.Inject

/** Schedules best-effort background synchronization when pending account work exists (`FR-002`). */
class ScheduleBackgroundSyncUseCase
@Inject
constructor(
    private val repository: SyncRepository,
) {
    operator fun invoke() {
        repository.scheduleBackgroundSyncIfNeeded()
    }
}
