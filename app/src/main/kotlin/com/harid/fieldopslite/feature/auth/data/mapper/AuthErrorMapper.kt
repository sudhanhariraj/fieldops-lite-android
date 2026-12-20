package com.harid.fieldopslite.feature.auth.data.mapper

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import javax.inject.Inject

/** Maps Firebase Auth and network exceptions strictly inside data to safe pure-Kotlin [AuthError] values (`FR-009`). */
class AuthErrorMapper
@Inject
constructor() {
    fun map(throwable: Throwable): AuthError = when (throwable) {
        is FirebaseAuthWeakPasswordException -> AuthError.WeakPassword(MIN_PASSWORD_LENGTH)
        is FirebaseAuthUserCollisionException -> AuthError.EmailAlreadyInUse
        is FirebaseAuthInvalidUserException -> mapErrorCode(throwable.errorCode)
        is FirebaseAuthInvalidCredentialsException -> mapErrorCode(throwable.errorCode)
        is FirebaseAuthException -> mapErrorCode(throwable.errorCode)
        is FirebaseNetworkException -> AuthError.NetworkUnavailable
        is FirebaseTooManyRequestsException -> AuthError.TooManyRequests
        else -> AuthError.Unknown
    }

    private fun mapErrorCode(errorCode: String): AuthError = when (errorCode) {
        "ERROR_INVALID_EMAIL" -> AuthError.InvalidEmail
        "ERROR_WEAK_PASSWORD" -> AuthError.WeakPassword(MIN_PASSWORD_LENGTH)
        "ERROR_EMAIL_ALREADY_IN_USE",
        "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL",
        -> AuthError.EmailAlreadyInUse
        "ERROR_USER_NOT_FOUND" -> AuthError.AccountNotFound
        "ERROR_USER_DISABLED" -> AuthError.UserDisabled
        "ERROR_WRONG_PASSWORD",
        "ERROR_INVALID_CREDENTIAL",
        -> AuthError.InvalidCredentials
        "ERROR_TOO_MANY_REQUESTS" -> AuthError.TooManyRequests
        "ERROR_USER_TOKEN_EXPIRED",
        "ERROR_REQUIRES_RECENT_LOGIN",
        "ERROR_CREDENTIAL_ALREADY_IN_USE",
        -> AuthError.RequiresRecentLogin
        "ERROR_NETWORK_REQUEST_FAILED" -> AuthError.NetworkUnavailable
        else -> AuthError.Unknown
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }
}
