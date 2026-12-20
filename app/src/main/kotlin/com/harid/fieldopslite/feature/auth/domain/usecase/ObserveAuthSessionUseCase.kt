package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes reactive authentication session updates (`FR-001`, `FR-004`). */
class ObserveAuthSessionUseCase
@Inject
constructor(
    private val repository: AuthRepository,
) {
    operator fun invoke(): Flow<AuthSession> = repository.observeSession()
}
