package com.harid.fieldopslite.feature.auth.data

import app.cash.turbine.test
import com.harid.fieldopslite.feature.auth.data.scope.SessionOwnerScopeProvider
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SessionOwnerScopeProviderTest {
    @Test
    fun `FR-006 FR-008 US3 maps AuthSession transitions cleanly between DeviceLocal and isolated Account scopes`() = runTest {
        val authRepository = FakeAuthRepository(initialSession = AuthSession.Loading)
        val provider = SessionOwnerScopeProvider(authRepository)

        assertEquals(OwnerScope.DeviceLocal, provider.currentOwnerScope())

        provider.observeActiveOwnerScope().test {
            assertEquals(OwnerScope.DeviceLocal, awaitItem())

            authRepository.setSession(
                AuthSession.Authenticated(AccountIdentity("uid-a", "a@fieldops.com")),
            )
            assertEquals(OwnerScope.Account("uid-a"), provider.currentOwnerScope())
            assertEquals(OwnerScope.Account("uid-a"), awaitItem())

            authRepository.signOut()
            assertEquals(OwnerScope.DeviceLocal, provider.currentOwnerScope())
            assertEquals(OwnerScope.DeviceLocal, awaitItem())

            authRepository.setSession(
                AuthSession.Authenticated(AccountIdentity("uid-b", "b@fieldops.com")),
            )
            assertEquals(OwnerScope.Account("uid-b"), awaitItem())

            authRepository.setSession(AuthSession.SessionExpired("b@fieldops.com"))
            assertEquals(OwnerScope.DeviceLocal, provider.currentOwnerScope())
            assertEquals(OwnerScope.DeviceLocal, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }
}
