package com.harid.fieldopslite.feature.auth.domain.model

/** Verified account identity representing an authenticated remote user (`FR-001`, `FR-006`). */
data class AccountIdentity(
    val userId: String,
    val email: String,
    val displayName: String? = null,
)
