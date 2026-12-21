package com.harid.fieldopslite.feature.settings.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/** Live account status rendered in the Settings Account section (`US4`, `FR-009`). */
@Immutable
sealed interface AccountStatusUi {
    data object SignedOutLocal : AccountStatusUi

    data class SignedIn(val email: String) : AccountStatusUi

    data class SessionExpired(val email: String? = null) : AccountStatusUi

    data object Unconfigured : AccountStatusUi
}

/** Live synchronization status rendered in the Settings Synchronization section (`FR-008`). */
@Immutable
sealed interface SyncStatusUi {
    data object LocalOnly : SyncStatusUi

    data object Unconfigured : SyncStatusUi

    data object Synced : SyncStatusUi

    data class Pending(val count: Int) : SyncStatusUi

    data object Syncing : SyncStatusUi

    data object Failed : SyncStatusUi

    data class Conflicted(val count: Int) : SyncStatusUi
}

/** UI state for the Settings screen. */
sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Content(
        val appInfo: com.harid.fieldopslite.feature.settings.domain.model.AppInfo,
        @param:StringRes val appearanceSummaryResId: Int,
        val accountStatus: AccountStatusUi = AccountStatusUi.SignedOutLocal,
        val syncStatus: SyncStatusUi = SyncStatusUi.LocalOnly,
    ) : SettingsUiState

    data class Error(@param:StringRes val messageResId: Int) : SettingsUiState
}

/** User actions dispatched from the Settings screen. */
sealed interface SettingsUiEvent {
    data object Retry : SettingsUiEvent

    data object OpenAccount : SettingsUiEvent

    data object OpenSyncStatus : SettingsUiEvent
}

/** One-shot navigation effects from the Settings screen. */
sealed interface SettingsEffect {
    data object NavigateToAccount : SettingsEffect

    data object NavigateToSyncStatus : SettingsEffect
}
