package com.harid.fieldopslite.feature.auth.presentation.mapper

import com.harid.fieldopslite.R
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText

/** Maps domain [AuthError] values to localized [UiText] resources. */
fun AuthError.toUiText(): UiText = when (this) {
    AuthError.BlankEmail -> UiText.Resource(R.string.error_auth_blank_email)
    AuthError.InvalidEmail -> UiText.Resource(R.string.error_auth_invalid_email)
    AuthError.BlankPassword -> UiText.Resource(R.string.error_auth_blank_password)
    is AuthError.WeakPassword -> UiText.Resource(R.string.error_auth_weak_password, listOf(minLength))
    AuthError.PasswordsDoNotMatch -> UiText.Resource(R.string.error_auth_passwords_do_not_match)
    AuthError.InvalidCredentials -> UiText.Resource(R.string.error_auth_invalid_credentials)
    AuthError.EmailAlreadyInUse -> UiText.Resource(R.string.error_auth_email_in_use)
    AuthError.AccountNotFound -> UiText.Resource(R.string.error_auth_account_not_found)
    AuthError.UserDisabled -> UiText.Resource(R.string.error_auth_user_disabled)
    AuthError.TooManyRequests -> UiText.Resource(R.string.error_auth_too_many_requests)
    AuthError.NetworkUnavailable -> UiText.Resource(R.string.error_auth_network_unavailable)
    AuthError.FirebaseNotConfigured -> UiText.Resource(R.string.error_auth_not_configured)
    AuthError.RequiresRecentLogin -> UiText.Resource(R.string.error_auth_requires_recent_login)
    AuthError.Unknown -> UiText.Resource(R.string.error_auth_unknown)
}
