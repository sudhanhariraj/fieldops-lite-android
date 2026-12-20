package com.harid.fieldopslite.feature.auth.domain.model

/** Lifecycle states for the current authentication session (`FR-001`, `FR-004`, `FR-005`). */
sealed interface AuthSession {
    data object Loading : AuthSession

    data object Unauthenticated : AuthSession

    data class Authenticated(val account: AccountIdentity) : AuthSession

    data class SessionExpired(val email: String? = null) : AuthSession
}
