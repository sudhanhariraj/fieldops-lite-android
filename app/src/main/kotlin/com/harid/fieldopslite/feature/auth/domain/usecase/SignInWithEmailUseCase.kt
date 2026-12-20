package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import javax.inject.Inject

/** Validates credentials and signs in an existing email/password account (`FR-001`, `FR-002`). */
class SignInWithEmailUseCase
@Inject
constructor(
    private val repository: AuthRepository,
    private val validator: AuthValidator,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        val (cleanEmail, validPassword) = when (val validation = validator.validateSignIn(email, password)) {
            is AppOutcome.Success -> validation.value
            is AppOutcome.Failure -> return validation
        }
        return repository.signInWithEmail(cleanEmail, validPassword)
    }
}
