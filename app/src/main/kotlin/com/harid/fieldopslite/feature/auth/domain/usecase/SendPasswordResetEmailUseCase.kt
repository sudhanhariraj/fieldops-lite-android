package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import javax.inject.Inject

/** Validates target email and requests a password-reset email (`FR-001`, `FR-002`). */
class SendPasswordResetEmailUseCase
@Inject
constructor(
    private val repository: AuthRepository,
    private val validator: AuthValidator,
) {
    suspend operator fun invoke(email: String): AppOutcome<Unit, AuthError> {
        val cleanEmail = when (val validation = validator.validateEmail(email)) {
            is AppOutcome.Success -> validation.value
            is AppOutcome.Failure -> return validation
        }
        return repository.sendPasswordResetEmail(cleanEmail)
    }
}
