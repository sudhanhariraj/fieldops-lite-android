package com.harid.fieldopslite.feature.auth.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import javax.inject.Inject

/** Pure-Kotlin client validation rules for authentication forms and identity normalization (`FR-002`). */
class AuthValidator
@Inject
constructor() {
    fun validateEmail(rawEmail: String): AppOutcome<String, AuthError> {
        val trimmed = rawEmail.trim()
        if (trimmed.isEmpty()) {
            return AppOutcome.Failure(AuthError.BlankEmail)
        }
        if (!EMAIL_REGEX.matches(trimmed)) {
            return AppOutcome.Failure(AuthError.InvalidEmail)
        }
        return AppOutcome.Success(trimmed)
    }

    fun validateSignIn(
        rawEmail: String,
        password: String,
    ): AppOutcome<Pair<String, String>, AuthError> {
        val email = when (val outcome = validateEmail(rawEmail)) {
            is AppOutcome.Success -> outcome.value
            is AppOutcome.Failure -> return outcome
        }
        validatePassword(password)?.let { return AppOutcome.Failure(it) }
        return AppOutcome.Success(email to password)
    }

    fun validatePassword(password: String): AuthError? = if (password.isBlank()) AuthError.BlankPassword else null

    fun validateRegistration(
        rawEmail: String,
        password: String,
        confirmPassword: String,
    ): AppOutcome<Pair<String, String>, AuthError> {
        val email = when (val outcome = validateEmail(rawEmail)) {
            is AppOutcome.Success -> outcome.value
            is AppOutcome.Failure -> return outcome
        }
        if (password.isBlank()) {
            return AppOutcome.Failure(AuthError.BlankPassword)
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return AppOutcome.Failure(AuthError.WeakPassword(MIN_PASSWORD_LENGTH))
        }
        if (password != confirmPassword) {
            return AppOutcome.Failure(AuthError.PasswordsDoNotMatch)
        }
        return AppOutcome.Success(email to password)
    }

    fun validateAccountIdentity(
        rawUserId: String,
        rawEmail: String,
        rawDisplayName: String?,
    ): AppOutcome<AccountIdentity, AuthError> {
        val uid = rawUserId.trim()
        if (uid.isEmpty()) {
            return AppOutcome.Failure(AuthError.Unknown)
        }
        val email = when (val outcome = validateEmail(rawEmail)) {
            is AppOutcome.Success -> outcome.value
            is AppOutcome.Failure -> return outcome
        }
        val displayName = rawDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        return AppOutcome.Success(
            AccountIdentity(
                userId = uid,
                email = email,
                displayName = displayName,
            ),
        )
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
