package com.harid.fieldopslite.feature.auth.data.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.data.datasource.AuthRemoteDataSource
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** Single source of truth for authentication session state backed by [AuthRemoteDataSource]. */
@Singleton
class FirebaseAuthRepository
@Inject
constructor(
    private val remoteDataSource: AuthRemoteDataSource,
) : AuthRepository {
    override val isFirebaseConfigured: Boolean
        get() = remoteDataSource.isConfigured

    override fun observeSession(): Flow<AuthSession> = remoteDataSource.observeAuthState()

    override fun currentSession(): AuthSession = remoteDataSource.currentSession()

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> = remoteDataSource.signInWithEmail(email, password)

    override suspend fun registerWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> = remoteDataSource.registerWithEmail(email, password)

    override suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError> = remoteDataSource.sendPasswordResetEmail(email)

    override suspend fun signOut(): AppOutcome<Unit, AuthError> = remoteDataSource.signOut()

    override suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError> = remoteDataSource.reauthenticateWithPassword(password)

    override suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError> = remoteDataSource.deleteCurrentUser()

    override suspend fun refreshSession(): AppOutcome<AuthSession, AuthError> = remoteDataSource.reloadCurrentUser()
}
