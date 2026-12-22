package com.harid.fieldopslite.feature.auth.presentation

import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText

/** Authentication form mode selected on the Account screen. */
enum class AccountAuthMode {
    SIGN_IN,
    REGISTER,
}

/** Immutable UI state for the Account screen (`FR-001`–`FR-012`). */
@Immutable
data class AccountUiState(
    val isLoading: Boolean = true,
    val isFirebaseConfigured: Boolean = true,
    val session: AuthSession = AuthSession.Unauthenticated,
    val authMode: AccountAuthMode = AccountAuthMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val confirmPasswordError: UiText? = null,
    val generalError: UiText? = null,
    val statusMessage: UiText? = null,
    val isSubmitting: Boolean = false,
    val showResetPasswordDialog: Boolean = false,
    val resetEmail: String = "",
    val resetError: UiText? = null,
    val isSendingReset: Boolean = false,
    val pendingChangeCount: Int = 0,
    val conflictCount: Int = 0,
    val showPendingSignOutDialog: Boolean = false,
    val isSigningOut: Boolean = false,
    val showDeleteAccountDialog: Boolean = false,
    val deletePassword: String = "",
    val isDeletePasswordVisible: Boolean = false,
    val deletePasswordError: UiText? = null,
    val deleteError: UiText? = null,
    val isDeletingAccount: Boolean = false,
)

/** User intents handled by [AccountViewModel]. */
sealed interface AccountUiEvent {
    data class SelectAuthMode(val mode: AccountAuthMode) : AccountUiEvent
    data class EmailChanged(val value: String) : AccountUiEvent
    data class PasswordChanged(val value: String) : AccountUiEvent
    data class ConfirmPasswordChanged(val value: String) : AccountUiEvent
    data object TogglePasswordVisibility : AccountUiEvent
    data object ToggleConfirmPasswordVisibility : AccountUiEvent
    data object SubmitAuthClicked : AccountUiEvent
    data object RequestResetPassword : AccountUiEvent
    data class ResetEmailChanged(val value: String) : AccountUiEvent
    data object ConfirmSendPasswordReset : AccountUiEvent
    data object DismissResetPasswordDialog : AccountUiEvent
    data object RequestSignOut : AccountUiEvent
    data object ConfirmSignOut : AccountUiEvent
    data object DismissSignOutDialog : AccountUiEvent
    data object RequestDeleteAccount : AccountUiEvent
    data class DeletePasswordChanged(val value: String) : AccountUiEvent
    data object ToggleDeletePasswordVisibility : AccountUiEvent
    data object ConfirmDeleteAccount : AccountUiEvent
    data object DismissDeleteAccountDialog : AccountUiEvent
    data object DismissStatusMessage : AccountUiEvent
    data object NavigateBackClicked : AccountUiEvent
}

/** One-shot navigation effects emitted by [AccountViewModel]. */
sealed interface AccountEffect {
    data object NavigateBack : AccountEffect
}
