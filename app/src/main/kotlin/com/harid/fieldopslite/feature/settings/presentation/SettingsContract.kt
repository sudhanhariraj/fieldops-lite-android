package com.harid.fieldopslite.feature.settings.presentation

import androidx.annotation.StringRes
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Content(
        val appInfo: AppInfo,
        @param:StringRes val appearanceSummaryResId: Int,
        val accountPlaceholderAvailable: Boolean = false,
        val syncPlaceholderAvailable: Boolean = false,
    ) : SettingsUiState

    data class Error(@param:StringRes val messageResId: Int) : SettingsUiState
}

sealed interface SettingsUiEvent {
    data object Retry : SettingsUiEvent

    data object OpenAccountPlaceholder : SettingsUiEvent

    data object OpenSyncStatusPlaceholder : SettingsUiEvent
}

sealed interface SettingsEffect {
    data object NavigateToAccountPlaceholder : SettingsEffect

    data object NavigateToSyncStatusPlaceholder : SettingsEffect
}
