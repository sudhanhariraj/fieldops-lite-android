package com.harid.fieldopslite.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.usecase.DeleteAccountUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.GetAuthConfigurationStatusUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.ObserveAuthSessionUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.RegisterWithEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SendPasswordResetEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SignInWithEmailUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.SignOutUseCase
import com.harid.fieldopslite.feature.auth.presentation.mapper.toUiText
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictsUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObservePendingChangesUseCase
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State holder for the Account screen managing auth, password reset, and offline logout (`US1`–`US4`). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountViewModel
@Inject
constructor(
    private val observeAuthSession: ObserveAuthSessionUseCase,
    private val getAuthConfigurationStatus: GetAuthConfigurationStatusUseCase,
    private val signInWithEmail: SignInWithEmailUseCase,
    private val registerWithEmail: RegisterWithEmailUseCase,
    private val sendPasswordResetEmail: SendPasswordResetEmailUseCase,
    private val signOut: SignOutUseCase,
    private val deleteAccount: DeleteAccountUseCase,
    private val getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val observePendingChanges: ObservePendingChangesUseCase,
    private val observeConflicts: ObserveConflictsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        AccountUiState(
            isLoading = true,
            isFirebaseConfigured = getAuthConfigurationStatus(),
        ),
    )
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<AccountEffect>(Channel.BUFFERED)
    val effects: Flow<AccountEffect> = effectChannel.receiveAsFlow()

    init {
        val pendingCountFlow = getActiveOwnerScope().flatMapLatest { scope ->
            when (scope) {
                is OwnerScope.Account -> observePendingChanges(scope).map { outcome ->
                    (outcome as? AppOutcome.Success)?.value?.size ?: 0
                }
                OwnerScope.DeviceLocal -> flowOf(0)
            }
        }

        val conflictCountFlow = getActiveOwnerScope().flatMapLatest { scope ->
            when (scope) {
                is OwnerScope.Account -> observeConflicts(scope).map { outcome ->
                    (outcome as? AppOutcome.Success)?.value?.size ?: 0
                }
                OwnerScope.DeviceLocal -> flowOf(0)
            }
        }

        viewModelScope.launch {
            combine(observeAuthSession(), pendingCountFlow, conflictCountFlow) { session, pendingCount, conflictCount ->
                Triple(session, pendingCount, conflictCount)
            }.collect { (session, pendingCount, conflictCount) ->
                _uiState.update { current ->
                    val prefilledEmail = if (
                        current.email.isBlank() &&
                        session is AuthSession.SessionExpired &&
                        !session.email.isNullOrBlank()
                    ) {
                        session.email
                    } else {
                        current.email
                    }
                    current.copy(
                        isLoading = false,
                        isFirebaseConfigured = getAuthConfigurationStatus(),
                        session = session,
                        pendingChangeCount = pendingCount,
                        conflictCount = conflictCount,
                        email = prefilledEmail,
                    )
                }
            }
        }
    }

    fun onEvent(event: AccountUiEvent) {
        when (event) {
            is AccountUiEvent.SelectAuthMode -> _uiState.update {
                it.copy(
                    authMode = event.mode,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    generalError = null,
                )
            }
            is AccountUiEvent.EmailChanged -> _uiState.update {
                it.copy(email = event.value, emailError = null, generalError = null)
            }
            is AccountUiEvent.PasswordChanged -> _uiState.update {
                it.copy(password = event.value, passwordError = null, generalError = null)
            }
            is AccountUiEvent.ConfirmPasswordChanged -> _uiState.update {
                it.copy(confirmPassword = event.value, confirmPasswordError = null, generalError = null)
            }
            AccountUiEvent.TogglePasswordVisibility -> _uiState.update {
                it.copy(isPasswordVisible = !it.isPasswordVisible)
            }
            AccountUiEvent.ToggleConfirmPasswordVisibility -> _uiState.update {
                it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible)
            }
            AccountUiEvent.SubmitAuthClicked -> submitAuth()
            AccountUiEvent.RequestResetPassword -> _uiState.update {
                it.copy(
                    showResetPasswordDialog = true,
                    resetEmail = it.email,
                    resetError = null,
                )
            }
            is AccountUiEvent.ResetEmailChanged -> _uiState.update {
                it.copy(resetEmail = event.value, resetError = null)
            }
            AccountUiEvent.ConfirmSendPasswordReset -> sendPasswordReset()
            AccountUiEvent.DismissResetPasswordDialog -> _uiState.update {
                it.copy(showResetPasswordDialog = false, resetError = null, isSendingReset = false)
            }
            AccountUiEvent.RequestSignOut -> handleRequestSignOut()
            AccountUiEvent.ConfirmSignOut -> {
                _uiState.update { it.copy(showPendingSignOutDialog = false) }
                performSignOut()
            }
            AccountUiEvent.DismissSignOutDialog -> _uiState.update {
                it.copy(showPendingSignOutDialog = false)
            }
            AccountUiEvent.RequestDeleteAccount -> _uiState.update {
                it.copy(
                    showDeleteAccountDialog = true,
                    deletePassword = "",
                    isDeletePasswordVisible = false,
                    deletePasswordError = null,
                    deleteError = null,
                )
            }
            is AccountUiEvent.DeletePasswordChanged -> _uiState.update {
                it.copy(deletePassword = event.value, deletePasswordError = null, deleteError = null)
            }
            AccountUiEvent.ToggleDeletePasswordVisibility -> _uiState.update {
                it.copy(isDeletePasswordVisible = !it.isDeletePasswordVisible)
            }
            AccountUiEvent.ConfirmDeleteAccount -> performDeleteAccount()
            AccountUiEvent.DismissDeleteAccountDialog -> _uiState.update {
                if (it.isDeletingAccount) {
                    it
                } else {
                    it.copy(
                        showDeleteAccountDialog = false,
                        deletePassword = "",
                        isDeletePasswordVisible = false,
                        deletePasswordError = null,
                        deleteError = null,
                    )
                }
            }
            AccountUiEvent.DismissStatusMessage -> _uiState.update {
                it.copy(statusMessage = null)
            }
            AccountUiEvent.NavigateBackClicked -> {
                effectChannel.trySend(AccountEffect.NavigateBack)
            }
        }
    }

    private fun submitAuth() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    generalError = null,
                    statusMessage = null,
                )
            }

            val outcome = when (snapshot.authMode) {
                AccountAuthMode.SIGN_IN -> signInWithEmail(snapshot.email, snapshot.password)
                AccountAuthMode.REGISTER -> registerWithEmail(
                    email = snapshot.email,
                    password = snapshot.password,
                    confirmPassword = snapshot.confirmPassword,
                )
            }

            when (outcome) {
                is AppOutcome.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        confirmPassword = "",
                        isPasswordVisible = false,
                        isConfirmPasswordVisible = false,
                        emailError = null,
                        passwordError = null,
                        confirmPasswordError = null,
                        generalError = null,
                    )
                }
                is AppOutcome.Failure -> applyAuthFailure(outcome.error)
            }
        }
    }

    private fun applyAuthFailure(error: AuthError) {
        val mapped = error.toUiText()
        _uiState.update { current ->
            when (error) {
                AuthError.BlankEmail, AuthError.InvalidEmail ->
                    current.copy(isSubmitting = false, emailError = mapped)
                AuthError.BlankPassword, is AuthError.WeakPassword ->
                    current.copy(isSubmitting = false, passwordError = mapped)
                AuthError.PasswordsDoNotMatch ->
                    current.copy(isSubmitting = false, confirmPasswordError = mapped)
                else ->
                    current.copy(isSubmitting = false, generalError = mapped)
            }
        }
    }

    private fun sendPasswordReset() {
        val snapshot = _uiState.value
        if (snapshot.isSendingReset) return
        val targetEmail = snapshot.resetEmail.trim()

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingReset = true, resetError = null) }
            when (val outcome = sendPasswordResetEmail(targetEmail)) {
                is AppOutcome.Success -> _uiState.update {
                    it.copy(
                        isSendingReset = false,
                        showResetPasswordDialog = false,
                        resetError = null,
                        statusMessage = UiText.Resource(R.string.auth_reset_sent_message, listOf(targetEmail)),
                    )
                }
                is AppOutcome.Failure -> _uiState.update {
                    it.copy(
                        isSendingReset = false,
                        resetError = outcome.error.toUiText(),
                    )
                }
            }
        }
    }

    private fun handleRequestSignOut() {
        if (_uiState.value.pendingChangeCount > 0) {
            _uiState.update { it.copy(showPendingSignOutDialog = true) }
        } else {
            performSignOut()
        }
    }

    private fun performSignOut() {
        val snapshot = _uiState.value
        if (snapshot.isSigningOut) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSigningOut = true, generalError = null) }
            when (val outcome = signOut()) {
                is AppOutcome.Success -> _uiState.update {
                    it.copy(
                        isSigningOut = false,
                        showPendingSignOutDialog = false,
                        password = "",
                        confirmPassword = "",
                    )
                }
                is AppOutcome.Failure -> _uiState.update {
                    it.copy(
                        isSigningOut = false,
                        showPendingSignOutDialog = false,
                        generalError = outcome.error.toUiText(),
                    )
                }
            }
        }
    }

    private fun performDeleteAccount() {
        val snapshot = _uiState.value
        if (snapshot.isDeletingAccount || snapshot.isSigningOut) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDeletingAccount = true,
                    deletePasswordError = null,
                    deleteError = null,
                    generalError = null,
                )
            }
            when (val outcome = deleteAccount(snapshot.deletePassword)) {
                is AppOutcome.Success -> _uiState.update {
                    it.copy(
                        isDeletingAccount = false,
                        showDeleteAccountDialog = false,
                        deletePassword = "",
                        isDeletePasswordVisible = false,
                        deletePasswordError = null,
                        deleteError = null,
                        password = "",
                        confirmPassword = "",
                        statusMessage = UiText.Resource(R.string.auth_delete_success_message),
                    )
                }
                is AppOutcome.Failure -> _uiState.update { current ->
                    val mapped = outcome.error.toUiText()
                    if (outcome.error == AuthError.BlankPassword) {
                        current.copy(isDeletingAccount = false, deletePasswordError = mapped)
                    } else {
                        current.copy(isDeletingAccount = false, deleteError = mapped)
                    }
                }
            }
        }
    }
}
