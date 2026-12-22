package com.harid.fieldopslite.feature.sync.domain.usecase

import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.PushSyncSignal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HandlePushSyncSignalUseCaseTest {
    private val authRepository = FakeAuthRepository()
    private val syncRepository = FakeSyncRepository()
    private val useCase = HandlePushSyncSignalUseCase(authRepository, syncRepository)

    @Test
    fun `FR-003 FR-004 ignores push wakeup when signed out or session expired`() {
        authRepository.setSession(AuthSession.Unauthenticated)
        assertFalse(useCase(PushSyncSignal(targetAccountId = "uid-a", reason = "remote_task_change")))
        assertEquals(0, syncRepository.scheduleCalls)

        authRepository.setSession(AuthSession.SessionExpired("alice@fieldops.com"))
        assertFalse(useCase(PushSyncSignal(targetAccountId = "uid-a", reason = "remote_task_change")))
        assertEquals(0, syncRepository.scheduleCalls)
    }

    @Test
    fun `FR-004 SC-002 ignores blank or cross-account push wakeups without leaking sync`() {
        authRepository.setSession(
            AuthSession.Authenticated(AccountIdentity("uid-a", "alice@fieldops.com")),
        )

        assertFalse(useCase(PushSyncSignal(targetAccountId = "   ", reason = "remote_task_change")))
        assertFalse(useCase(PushSyncSignal(targetAccountId = "uid-b", reason = "remote_task_change")))
        assertEquals(0, syncRepository.scheduleCalls)
    }

    @Test
    fun `FR-003 SC-002 schedules background sync when signal matches authenticated account`() {
        authRepository.setSession(
            AuthSession.Authenticated(AccountIdentity("uid-a", "alice@fieldops.com")),
        )

        assertTrue(useCase(PushSyncSignal(targetAccountId = " uid-a ", reason = "remote_task_change")))
        assertEquals(1, syncRepository.scheduleCalls)
    }
}
