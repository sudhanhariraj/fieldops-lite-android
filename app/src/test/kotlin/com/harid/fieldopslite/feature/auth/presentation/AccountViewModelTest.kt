package com.harid.fieldopslite.feature.auth.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.auth.data.scope.SessionOwnerScopeProvider
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.usecase.DeleteAccountUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.GetAuthConfigurationStatusUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.ObserveAuthSessionUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.RegisterWithEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SendPasswordResetEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SignInWithEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SignOutUseCase
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import com.harid.fieldopslite.feature.auth.presentation.mapper.toUiText
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictsUseCase
import com.harid.fieldopslite.feature.task.domain.FakeTaskOutboxRepository
import com.harid.fieldopslite.feature.task.domain.FakeTaskRemoteRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObservePendingChangesUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val authRepository = FakeAuthRepository()
    private val outboxRepository = FakeTaskOutboxRepository()
    private val taskRemoteRepository = FakeTaskRemoteRepository()
    private val syncRepository = FakeSyncRepository()
    private val validator = AuthValidator()

    private fun createViewModel(): AccountViewModel {
        val ownerScopeProvider = SessionOwnerScopeProvider(authRepository)
        return AccountViewModel(
            observeAuthSession = ObserveAuthSessionUseCase(authRepository),
            getAuthConfigurationStatus = GetAuthConfigurationStatusUseCase(authRepository),
            signInWithEmail = SignInWithEmailUseCase(authRepository, validator),
            registerWithEmail = RegisterWithEmailUseCase(authRepository, validator),
            sendPasswordResetEmail = SendPasswordResetEmailUseCase(authRepository, validator),
            signOut = SignOutUseCase(authRepository),
            deleteAccount = DeleteAccountUseCase(authRepository, taskRemoteRepository, syncRepository, validator),
            getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
            observePendingChanges = ObservePendingChangesUseCase(outboxRepository, TaskValidator()),
            observeConflicts = ObserveConflictsUseCase(syncRepository),
        )
    }

    @Test
    fun `FR-002 FR-009 maps all AuthError variants to localized UiText resources`() {
        assertEquals(UiText.Resource(R.string.error_auth_blank_email), AuthError.BlankEmail.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_invalid_email), AuthError.InvalidEmail.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_blank_password), AuthError.BlankPassword.toUiText())
        assertEquals(
            UiText.Resource(R.string.error_auth_weak_password, listOf(6)),
            AuthError.WeakPassword(6).toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_auth_passwords_do_not_match),
            AuthError.PasswordsDoNotMatch.toUiText(),
        )
        assertEquals(UiText.Resource(R.string.error_auth_invalid_credentials), AuthError.InvalidCredentials.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_email_in_use), AuthError.EmailAlreadyInUse.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_account_not_found), AuthError.AccountNotFound.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_user_disabled), AuthError.UserDisabled.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_too_many_requests), AuthError.TooManyRequests.toUiText())
        assertEquals(UiText.Resource(R.string.error_auth_network_unavailable), AuthError.NetworkUnavailable.toUiText())
        assertEquals(
            UiText.Resource(R.string.error_auth_not_configured),
            AuthError.FirebaseNotConfigured.toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_auth_requires_recent_login),
            AuthError.RequiresRecentLogin.toUiText(),
        )
        assertEquals(UiText.Resource(R.string.error_auth_unknown), AuthError.Unknown.toUiText())
    }

    @Test
    fun `FR-001 FR-002 US1 signIn, register validation, and unconfigured Firebase fallback work cleanly`() = runTest {
        authRepository.isFirebaseConfigured = false
        val unconfiguredVm = createViewModel()
        advanceUntilIdle()
        assertFalse(unconfiguredVm.uiState.value.isFirebaseConfigured)

        authRepository.isFirebaseConfigured = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(AccountUiEvent.EmailChanged("bad"))
        viewModel.onEvent(AccountUiEvent.PasswordChanged("secret1"))
        viewModel.onEvent(AccountUiEvent.SubmitAuthClicked)
        advanceUntilIdle()
        assertEquals(UiText.Resource(R.string.error_auth_invalid_email), viewModel.uiState.value.emailError)

        viewModel.onEvent(AccountUiEvent.SelectAuthMode(AccountAuthMode.REGISTER))
        viewModel.onEvent(AccountUiEvent.EmailChanged("worker@fieldops.com"))
        viewModel.onEvent(AccountUiEvent.PasswordChanged("123456"))
        viewModel.onEvent(AccountUiEvent.ConfirmPasswordChanged("mismatch"))
        viewModel.onEvent(AccountUiEvent.SubmitAuthClicked)
        advanceUntilIdle()
        assertEquals(
            UiText.Resource(R.string.error_auth_passwords_do_not_match),
            viewModel.uiState.value.confirmPasswordError,
        )

        viewModel.onEvent(AccountUiEvent.ConfirmPasswordChanged("123456"))
        viewModel.onEvent(AccountUiEvent.SubmitAuthClicked)
        advanceUntilIdle()
        val session = viewModel.uiState.value.session as AuthSession.Authenticated
        assertEquals("worker@fieldops.com", session.account.email)
    }

    @Test
    fun `FR-001 FR-002 US1 password reset pre-fills email, surfaces errors, and shows confirmation`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(AccountUiEvent.EmailChanged("worker@fieldops.com"))
        viewModel.onEvent(AccountUiEvent.RequestResetPassword)
        assertTrue(viewModel.uiState.value.showResetPasswordDialog)
        assertEquals("worker@fieldops.com", viewModel.uiState.value.resetEmail)

        authRepository.forcedResetError = AuthError.NetworkUnavailable
        viewModel.onEvent(AccountUiEvent.ConfirmSendPasswordReset)
        advanceUntilIdle()
        assertEquals(UiText.Resource(R.string.error_auth_network_unavailable), viewModel.uiState.value.resetError)
        assertTrue(viewModel.uiState.value.showResetPasswordDialog)

        authRepository.forcedResetError = null
        viewModel.onEvent(AccountUiEvent.ConfirmSendPasswordReset)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showResetPasswordDialog)
        assertEquals(
            UiText.Resource(R.string.auth_reset_sent_message, listOf("worker@fieldops.com")),
            viewModel.uiState.value.statusMessage,
        )
    }

    @Test
    fun `FR-007 FR-008 US2 offline logout signs out directly when 0 pending or warns when pending changes exist`() = runTest {
        val alice = AccountIdentity("uid-alice", "alice@fieldops.com")
        authRepository.setSession(AuthSession.Authenticated(alice))
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Pending count == 0 -> immediate sign out
        viewModel.onEvent(AccountUiEvent.RequestSignOut)
        advanceUntilIdle()
        assertEquals(AuthSession.Unauthenticated, viewModel.uiState.value.session)
        assertEquals(1, authRepository.signOutCallCount)

        // Re-authenticate with 2 pending changes -> warning dialog required
        authRepository.setSession(AuthSession.Authenticated(alice))
        outboxRepository.setPendingChanges(
            listOf(
                samplePendingChange("op-1", OwnerScope.Account("uid-alice"), 1L),
                samplePendingChange("op-2", OwnerScope.Account("uid-alice"), 2L),
            ),
        )
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.pendingChangeCount)

        viewModel.onEvent(AccountUiEvent.RequestSignOut)
        assertTrue(viewModel.uiState.value.showPendingSignOutDialog)
        assertEquals(1, authRepository.signOutCallCount)

        viewModel.onEvent(AccountUiEvent.DismissSignOutDialog)
        assertFalse(viewModel.uiState.value.showPendingSignOutDialog)

        viewModel.onEvent(AccountUiEvent.RequestSignOut)
        viewModel.onEvent(AccountUiEvent.ConfirmSignOut)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showPendingSignOutDialog)
        assertEquals(AuthSession.Unauthenticated, viewModel.uiState.value.session)
        assertEquals(2, authRepository.signOutCallCount)
        // Isolated outbox changes remain untouched in Account A partition
        assertNull(outboxRepository.forcedError)
        assertEquals(
            2,
            (
                outboxRepository.getPendingChanges(OwnerScope.Account("uid-alice"))
                    as com.harid.fieldopslite.core.common.AppOutcome.Success
                ).value.size,
        )
    }

    @Test
    fun `FR-001 FR-002 FR-004 delete account confirms warnings, validates password, handles errors, and completes`() = runTest {
        val alice = AccountIdentity("uid-alice", "alice@fieldops.com")
        authRepository.setSession(AuthSession.Authenticated(alice))
        outboxRepository.setPendingChanges(
            listOf(samplePendingChange("op-1", OwnerScope.Account("uid-alice"), 1L)),
        )
        syncRepository.conflictsFlow.value = com.harid.fieldopslite.core.common.AppOutcome.Success(
            listOf(
                com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot(
                    conflictId = "c-1",
                    ownerScope = OwnerScope.Account("uid-alice"),
                    taskId = "task-1",
                    localTask = com.harid.fieldopslite.feature.task.domain.model.Task(
                        id = "task-1",
                        ownerScope = OwnerScope.Account("uid-alice"),
                        title = "Local",
                        description = "",
                        priority = TaskPriority.MEDIUM,
                        status = TaskStatus.TODO,
                        dueDate = null,
                        createdAt = Instant.parse("2026-12-20T12:00:00Z"),
                        updatedAt = Instant.parse("2026-12-20T12:00:00Z"),
                        deletedAt = null,
                        revision = 1L,
                    ),
                    remoteRecord = RemoteTaskRecord(
                        task = com.harid.fieldopslite.feature.task.domain.model.Task(
                            id = "task-1",
                            ownerScope = OwnerScope.Account("uid-alice"),
                            title = "Remote",
                            description = "",
                            priority = TaskPriority.MEDIUM,
                            status = TaskStatus.TODO,
                            dueDate = null,
                            createdAt = Instant.parse("2026-12-20T12:00:00Z"),
                            updatedAt = Instant.parse("2026-12-20T12:05:00Z"),
                            deletedAt = null,
                            revision = 2L,
                        ),
                        serverUpdatedAt = Instant.parse("2026-12-20T12:05:00Z"),
                        lastOperationId = "op-remote",
                    ),
                    detectedAt = Instant.parse("2026-12-20T12:06:00Z"),
                ),
            ),
        )

        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.pendingChangeCount)
        assertEquals(1, viewModel.uiState.value.conflictCount)

        viewModel.onEvent(AccountUiEvent.RequestDeleteAccount)
        assertTrue(viewModel.uiState.value.showDeleteAccountDialog)

        // Blank password rejected inline
        viewModel.onEvent(AccountUiEvent.ConfirmDeleteAccount)
        advanceUntilIdle()
        assertEquals(
            UiText.Resource(R.string.error_auth_blank_password),
            viewModel.uiState.value.deletePasswordError,
        )
        assertTrue(viewModel.uiState.value.showDeleteAccountDialog)

        // Wrong password surfaces cleanly without closing dialog or clearing partition
        authRepository.forcedReauthError = AuthError.InvalidCredentials
        viewModel.onEvent(AccountUiEvent.DeletePasswordChanged("wrongpass"))
        viewModel.onEvent(AccountUiEvent.ToggleDeletePasswordVisibility)
        assertTrue(viewModel.uiState.value.isDeletePasswordVisible)
        viewModel.onEvent(AccountUiEvent.ConfirmDeleteAccount)
        advanceUntilIdle()
        assertEquals(
            UiText.Resource(R.string.error_auth_invalid_credentials),
            viewModel.uiState.value.deleteError,
        )
        assertTrue(viewModel.uiState.value.showDeleteAccountDialog)
        assertEquals(0, syncRepository.clearedPartitions.size)

        // Valid deletion succeeds and transitions cleanly back to Unauthenticated / DeviceLocal
        authRepository.forcedReauthError = null
        viewModel.onEvent(AccountUiEvent.DeletePasswordChanged("secret123"))
        viewModel.onEvent(AccountUiEvent.ConfirmDeleteAccount)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showDeleteAccountDialog)
        assertEquals(AuthSession.Unauthenticated, viewModel.uiState.value.session)
        assertEquals(listOf("uid-alice"), taskRemoteRepository.deleteAllOwners)
        assertEquals(listOf(OwnerScope.Account("uid-alice")), syncRepository.clearedPartitions)
        assertEquals(
            UiText.Resource(R.string.auth_delete_success_message),
            viewModel.uiState.value.statusMessage,
        )
    }

    @Test
    fun `FR-004 US4 NavigateBackClicked emits NavigateBack effect`() = runTest {
        val viewModel = createViewModel()
        viewModel.effects.test {
            viewModel.onEvent(AccountUiEvent.NavigateBackClicked)
            assertEquals(AccountEffect.NavigateBack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun samplePendingChange(
        opId: String,
        scope: OwnerScope.Account,
        seq: Long,
    ): PendingChange = PendingChange(
        operationId = opId,
        ownerScope = scope,
        taskId = "task-$seq",
        operationType = PendingOperationType.CREATE,
        baseRevision = 0L,
        sequenceNumber = seq,
        title = "Task $seq",
        description = "",
        priority = TaskPriority.MEDIUM,
        status = TaskStatus.TODO,
        dueDate = null,
        deletedAt = null,
        createdAt = Instant.parse("2026-12-20T12:00:00Z"),
        updatedAt = Instant.parse("2026-12-20T12:00:00Z"),
        attemptCount = 0,
    )
}
