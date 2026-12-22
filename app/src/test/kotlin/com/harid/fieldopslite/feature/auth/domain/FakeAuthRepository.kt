package com.harid.fieldopslite.feature.auth.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pure in-memory fake [AuthRepository] for deterministic domain and ViewModel unit tests. */
class FakeAuthRepository(
    initialSession: AuthSession = AuthSession.Unauthenticated,
    override var isFirebaseConfigured: Boolean = true,
) : AuthRepository {
    private val sessionFlow = MutableStateFlow(initialSession)

    var forcedSignInError: AuthError? = null
    var forcedRegisterError: AuthError? = null
    var forcedResetError: AuthError? = null
    var forcedSignOutError: AuthError? = null
    var forcedReauthError: AuthError? = null
    var forcedDeleteUserError: AuthError? = null
    var forcedRefreshResult: AppOutcome<AuthSession, AuthError>? = null

    val signInCalls = mutableListOf<Pair<String, String>>()
    val registerCalls = mutableListOf<Pair<String, String>>()
    val resetCalls = mutableListOf<String>()
    val reauthenticateCalls = mutableListOf<String>()
    var signOutCallCount: Int = 0
    var deleteUserCallCount: Int = 0

    override fun observeSession(): Flow<AuthSession> = sessionFlow.asStateFlow()

    override fun currentSession(): AuthSession = sessionFlow.value

    fun setSession(session: AuthSession) {
        sessionFlow.value = session
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        signInCalls += email to password
        forcedSignInError?.let { return AppOutcome.Failure(it) }
        val account = AccountIdentity(userId = "uid-${email.substringBefore('@')}", email = email)
        sessionFlow.value = AuthSession.Authenticated(account)
        return AppOutcome.Success(account)
    }

    override suspend fun registerWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        registerCalls += email to password
        forcedRegisterError?.let { return AppOutcome.Failure(it) }
        val account = AccountIdentity(userId = "uid-${email.substringBefore('@')}", email = email)
        sessionFlow.value = AuthSession.Authenticated(account)
        return AppOutcome.Success(account)
    }

    override suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError> {
        resetCalls += email
        forcedResetError?.let { return AppOutcome.Failure(it) }
        return AppOutcome.Success(Unit)
    }

    override suspend fun signOut(): AppOutcome<Unit, AuthError> {
        signOutCallCount++
        forcedSignOutError?.let { return AppOutcome.Failure(it) }
        sessionFlow.value = AuthSession.Unauthenticated
        return AppOutcome.Success(Unit)
    }

    override suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError> {
        reauthenticateCalls += password
        forcedReauthError?.let { return AppOutcome.Failure(it) }
        return AppOutcome.Success(Unit)
    }

    override suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError> {
        deleteUserCallCount++
        forcedDeleteUserError?.let { return AppOutcome.Failure(it) }
        sessionFlow.value = AuthSession.Unauthenticated
        return AppOutcome.Success(Unit)
    }

    override suspend fun refreshSession(): AppOutcome<AuthSession, AuthError> {
        forcedRefreshResult?.let {
            if (it is AppOutcome.Success) {
                sessionFlow.value = it.value
            }
            return it
        }
        return AppOutcome.Success(sessionFlow.value)
    }
}
