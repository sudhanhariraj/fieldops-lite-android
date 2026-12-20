package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Signs out the active authenticated session safely offline without modifying local partition data (`FR-007`, `FR-008`). */
class SignOutUseCase
@Inject
constructor(
    private val repository: AuthRepository,
) {
    suspend operator fun invoke(): AppOutcome<Unit, AuthError> = repository.signOut()
}
