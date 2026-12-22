package com.harid.fieldopslite.feature.auth.data

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.data.datasource.AuthRemoteDataSource
import com.harid.fieldopslite.feature.auth.data.repository.FirebaseAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class FirebaseAuthRepositoryTest {
    @Test
    fun `FR-011 SC-003 unconfigured Firebase returns safe fallback without crashing`() = runTest {
        val remote = FakeAuthRemoteDataSource(configured = false)
        val repository = FirebaseAuthRepository(remote)

        assertFalse(repository.isFirebaseConfigured)
        assertEquals(AuthSession.Unauthenticated, repository.currentSession())
        assertEquals(
            AppOutcome.Failure(AuthError.FirebaseNotConfigured),
            repository.signInWithEmail("worker@fieldops.com", "secret1"),
        )
        assertEquals(
            AppOutcome.Failure(AuthError.FirebaseNotConfigured),
            repository.registerWithEmail("worker@fieldops.com", "secret1"),
        )
        assertEquals(
            AppOutcome.Failure(AuthError.FirebaseNotConfigured),
            repository.sendPasswordResetEmail("worker@fieldops.com"),
        )
        assertEquals(AppOutcome.Success(Unit), repository.signOut())
    }

    @Test
    fun `FR-001 FR-005 FR-007 US2 offline signOut and session expiration emit accurate AuthSession states`() = runTest {
        val remote = FakeAuthRemoteDataSource(configured = true)
        val repository = FirebaseAuthRepository(remote)

        repository.observeSession().test {
            assertEquals(AuthSession.Unauthenticated, awaitItem())

            val identity = AccountIdentity("uid-1", "worker@fieldops.com")
            assertEquals(AppOutcome.Success(identity), repository.signInWithEmail("worker@fieldops.com", "secret1"))
            assertEquals(AuthSession.Authenticated(identity), awaitItem())

            remote.forceRefreshSession = AppOutcome.Success(AuthSession.SessionExpired("worker@fieldops.com"))
            repository.refreshSession()
            assertEquals(AuthSession.SessionExpired("worker@fieldops.com"), awaitItem())

            assertEquals(AppOutcome.Success(Unit), repository.signOut())
            assertEquals(AuthSession.Unauthenticated, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeAuthRemoteDataSource(
        private val configured: Boolean,
    ) : AuthRemoteDataSource {
        private val sessionFlow = MutableStateFlow<AuthSession>(AuthSession.Unauthenticated)
        var forceRefreshSession: AppOutcome<AuthSession, AuthError>? = null

        override val isConfigured: Boolean
            get() = configured

        override fun observeAuthState(): Flow<AuthSession> = sessionFlow.asStateFlow()

        override fun currentSession(): AuthSession = sessionFlow.value

        override suspend fun signInWithEmail(
            email: String,
            password: String,
        ): AppOutcome<AccountIdentity, AuthError> {
            if (!configured) return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
            val account = AccountIdentity("uid-1", email)
            sessionFlow.value = AuthSession.Authenticated(account)
            return AppOutcome.Success(account)
        }

        override suspend fun registerWithEmail(
            email: String,
            password: String,
        ): AppOutcome<AccountIdentity, AuthError> {
            if (!configured) return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
            val account = AccountIdentity("uid-1", email)
            sessionFlow.value = AuthSession.Authenticated(account)
            return AppOutcome.Success(account)
        }

        override suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError> = if (!configured) AppOutcome.Failure(AuthError.FirebaseNotConfigured) else AppOutcome.Success(Unit)

        override suspend fun signOut(): AppOutcome<Unit, AuthError> {
            sessionFlow.value = AuthSession.Unauthenticated
            return AppOutcome.Success(Unit)
        }

        override suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError> = if (!configured) AppOutcome.Failure(AuthError.FirebaseNotConfigured) else AppOutcome.Success(Unit)

        override suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError> {
            if (!configured) return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
            sessionFlow.value = AuthSession.Unauthenticated
            return AppOutcome.Success(Unit)
        }

        override suspend fun reloadCurrentUser(): AppOutcome<AuthSession, AuthError> {
            forceRefreshSession?.let {
                if (it is AppOutcome.Success) {
                    sessionFlow.value = it.value
                }
                return it
            }
            return AppOutcome.Success(sessionFlow.value)
        }
    }
}
