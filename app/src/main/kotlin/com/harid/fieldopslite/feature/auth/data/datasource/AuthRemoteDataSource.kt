package com.harid.fieldopslite.feature.auth.data.datasource

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

/** Data source abstraction shielding [com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository] from Firebase SDKs. */
interface AuthRemoteDataSource {
    val isConfigured: Boolean

    fun observeAuthState(): Flow<AuthSession>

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

    suspend fun reloadCurrentUser(): AppOutcome<AuthSession, AuthError>
}
