package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import javax.inject.Inject

/** Validates registration fields and creates a new email/password account (`FR-001`, `FR-002`). */
class RegisterWithEmailUseCase
@Inject
constructor(
    private val repository: AuthRepository,
    private val validator: AuthValidator,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        confirmPassword: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        val (cleanEmail, validPassword) = when (
            val validation = validator.validateRegistration(email, password, confirmPassword)
        ) {
            is AppOutcome.Success -> validation.value
            is AppOutcome.Failure -> return validation
        }
        return repository.registerWithEmail(cleanEmail, validPassword)
    }
}
