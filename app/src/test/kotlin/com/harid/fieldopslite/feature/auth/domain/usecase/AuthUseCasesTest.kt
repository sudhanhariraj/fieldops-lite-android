package com.harid.fieldopslite.feature.auth.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AuthUseCasesTest {
    private val repository = FakeAuthRepository()
    private val validator = AuthValidator()

    private val observeSession = ObserveAuthSessionUseCase(repository)
    private val getConfigStatus = GetAuthConfigurationStatusUseCase(repository)
    private val signIn = SignInWithEmailUseCase(repository, validator)
    private val register = RegisterWithEmailUseCase(repository, validator)
    private val sendPasswordReset = SendPasswordResetEmailUseCase(repository, validator)
    private val signOut = SignOutUseCase(repository)
    private val refreshSession = RefreshAuthSessionUseCase(repository)

    @Test
    fun `FR-001 FR-002 US1 signIn validates locally before delegating to repository`() = runTest {
        val invalid = signIn("bad-email", "123456")
        assertEquals(AppOutcome.Failure(AuthError.InvalidEmail), invalid)
        assertTrue(repository.signInCalls.isEmpty())

        val valid = signIn(" user@fieldops.com ", "secret1") as AppOutcome.Success
        assertEquals("user@fieldops.com", valid.value.email)
        assertEquals(listOf("user@fieldops.com" to "secret1"), repository.signInCalls)
    }

    @Test
    fun `FR-001 FR-002 US1 register validates confirmation and delegates`() = runTest {
        val mismatch = register("user@fieldops.com", "123456", "999999")
        assertEquals(AppOutcome.Failure(AuthError.PasswordsDoNotMatch), mismatch)
        assertTrue(repository.registerCalls.isEmpty())

        val valid = register(" new@fieldops.com ", "123456", "123456") as AppOutcome.Success
        assertEquals("new@fieldops.com", valid.value.email)
    }

    @Test
    fun `FR-001 FR-002 US1 SC-001 password reset validates email and surfaces remote error`() = runTest {
        assertEquals(AppOutcome.Failure(AuthError.BlankEmail), sendPasswordReset("  "))
        assertTrue(repository.resetCalls.isEmpty())

        repository.forcedResetError = AuthError.NetworkUnavailable
        assertEquals(
            AppOutcome.Failure(AuthError.NetworkUnavailable),
            sendPasswordReset(" user@fieldops.com "),
        )
        assertEquals(listOf("user@fieldops.com"), repository.resetCalls)
    }

    @Test
    fun `FR-001 FR-005 FR-007 US2 observe, refresh, config check, and signOut work accurately`() = runTest {
        assertTrue(getConfigStatus())
        repository.isFirebaseConfigured = false
        assertFalse(getConfigStatus())

        observeSession().test {
            assertEquals(AuthSession.Unauthenticated, awaitItem())

            val identity = AccountIdentity("uid-1", "worker@fieldops.com")
            repository.setSession(AuthSession.Authenticated(identity))
            assertEquals(AuthSession.Authenticated(identity), awaitItem())

            repository.forcedRefreshResult = AppOutcome.Success(AuthSession.SessionExpired("worker@fieldops.com"))
            refreshSession()
            assertEquals(AuthSession.SessionExpired("worker@fieldops.com"), awaitItem())

            signOut()
            assertEquals(AuthSession.Unauthenticated, awaitItem())
            assertEquals(1, repository.signOutCallCount)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
