package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.task.domain.FakeTaskRemoteRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DeleteAccountUseCaseTest {
    private val alice = AccountIdentity("uid-alice", "alice@fieldops.com")
    private val authRepository = FakeAuthRepository(AuthSession.Authenticated(alice))
    private val taskRemoteRepository = FakeTaskRemoteRepository()
    private val syncRepository = FakeSyncRepository()
    private val useCase =
        DeleteAccountUseCase(
            authRepository = authRepository,
            taskRemoteRepository = taskRemoteRepository,
            syncRepository = syncRepository,
            validator = AuthValidator(),
        )

    @Test
    fun `FR-002 FR-004 blank password fails without touching auth, remote, or local data`() = runTest {
        val result = useCase("   ")
        assertEquals(AppOutcome.Failure(AuthError.BlankPassword), result)
        assertEquals(0, authRepository.reauthenticateCalls.size)
        assertEquals(0, taskRemoteRepository.deleteAllOwners.size)
        assertEquals(0, syncRepository.clearedPartitions.size)
    }

    @Test
    fun `FR-006 unconfigured firebase refuses deletion safely`() = runTest {
        authRepository.isFirebaseConfigured = false
        val result = useCase("secret123")
        assertEquals(AppOutcome.Failure(AuthError.FirebaseNotConfigured), result)
        assertEquals(0, taskRemoteRepository.deleteAllOwners.size)
        assertEquals(0, syncRepository.clearedPartitions.size)
    }

    @Test
    fun `FR-004 wrong password aborts before sync cancel, remote erasure, or local purge`() = runTest {
        authRepository.forcedReauthError = AuthError.InvalidCredentials
        val result = useCase("wrongpass")
        assertEquals(AppOutcome.Failure(AuthError.InvalidCredentials), result)
        assertEquals(0, syncRepository.cancelledScopes.size)
        assertEquals(0, taskRemoteRepository.deleteAllOwners.size)
        assertEquals(0, authRepository.deleteUserCallCount)
        assertEquals(0, syncRepository.clearedPartitions.size)
    }

    @Test
    fun `FR-006 offline or remote erasure failure keeps auth account and local partition intact for retry`() = runTest {
        taskRemoteRepository.nextDeleteAllOutcome = AppOutcome.Failure(RemoteTaskError.NetworkUnavailable)
        val result = useCase("secret123")
        assertEquals(AppOutcome.Failure(AuthError.NetworkUnavailable), result)
        assertEquals(listOf(OwnerScope.Account("uid-alice")), syncRepository.cancelledScopes)
        assertEquals(listOf("uid-alice"), taskRemoteRepository.deleteAllOwners)
        assertEquals(0, authRepository.deleteUserCallCount)
        assertEquals(0, syncRepository.clearedPartitions.size)
    }

    @Test
    fun `FR-003 FR-005 SC-001 happy path runs ordered deletion and clears only deleted account partition`() = runTest {
        val result = useCase("secret123")
        assertEquals(AppOutcome.Success(Unit), result)
        assertEquals(listOf("secret123"), authRepository.reauthenticateCalls)
        assertEquals(listOf(OwnerScope.Account("uid-alice")), syncRepository.cancelledScopes)
        assertEquals(listOf("uid-alice"), taskRemoteRepository.deleteAllOwners)
        assertEquals(1, authRepository.deleteUserCallCount)
        assertEquals(listOf(OwnerScope.Account("uid-alice")), syncRepository.clearedPartitions)
        assertTrue(authRepository.currentSession() is AuthSession.Unauthenticated)
    }

    @Test
    fun `FR-005 local storage cleanup failure surfaces cleanly after remote and auth deletion`() = runTest {
        syncRepository.nextClearPartitionOutcome = AppOutcome.Failure(SyncError.StorageFailure)
        val result = useCase("secret123")
        assertEquals(AppOutcome.Failure(AuthError.Unknown), result)
        assertEquals(1, authRepository.deleteUserCallCount)
    }
}
