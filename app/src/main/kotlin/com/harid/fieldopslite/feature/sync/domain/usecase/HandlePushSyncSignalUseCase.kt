package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.sync.domain.model.PushSyncSignal
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import javax.inject.Inject

/**
 * Validates incoming remote change push signals against the active authenticated owner and
 * schedules coordinated WorkManager sync only for matching signed-in accounts (`FR-003`, `FR-004`).
 */
class HandlePushSyncSignalUseCase
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val syncRepository: SyncRepository,
) {
    operator fun invoke(signal: PushSyncSignal): Boolean {
        val targetAccountId = signal.targetAccountId.trim()
        if (targetAccountId.isEmpty()) return false

        val session = authRepository.currentSession()
        if (session !is AuthSession.Authenticated) return false
        if (session.account.userId != targetAccountId) return false

        syncRepository.scheduleBackgroundSyncIfNeeded()
        return true
    }
}
