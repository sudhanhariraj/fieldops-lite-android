package com.harid.fieldopslite.feature.auth.domain.model

/** Pure-Kotlin domain authentication errors mapped safely from validation and Firebase results (`FR-002`, `FR-009`). */
sealed interface AuthError {
    data object BlankEmail : AuthError

    data object InvalidEmail : AuthError

    data object BlankPassword : AuthError

    data class WeakPassword(val minLength: Int) : AuthError

    data object PasswordsDoNotMatch : AuthError

    data object InvalidCredentials : AuthError

    data object EmailAlreadyInUse : AuthError

    data object AccountNotFound : AuthError

    data object UserDisabled : AuthError

    data object TooManyRequests : AuthError

    data object NetworkUnavailable : AuthError

    data object FirebaseNotConfigured : AuthError

    data object RequiresRecentLogin : AuthError

    data object Unknown : AuthError
}
