package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Refreshes the active session to detect remote revocation or expiration (`FR-005`). */
class RefreshAuthSessionUseCase
@Inject
constructor(
    private val repository: AuthRepository,
) {
    suspend operator fun invoke(): AppOutcome<AuthSession, AuthError> = repository.refreshSession()
}
