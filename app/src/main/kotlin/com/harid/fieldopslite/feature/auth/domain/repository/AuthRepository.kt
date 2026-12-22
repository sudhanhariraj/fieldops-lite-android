package com.harid.fieldopslite.feature.auth.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

/** Pure-Kotlin authentication repository contract keeping Firebase SDK types isolated inside data (`FR-009`). */
interface AuthRepository {
    val isFirebaseConfigured: Boolean

    fun observeSession(): Flow<AuthSession>

    fun currentSession(): AuthSession

    suspend fun signInWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError>

    suspend fun registerWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError>

    suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError>

    suspend fun signOut(): AppOutcome<Unit, AuthError>

    suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError>

    suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError>

    suspend fun refreshSession(): AppOutcome<AuthSession, AuthError>
}
