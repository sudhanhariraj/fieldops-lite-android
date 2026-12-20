package com.harid.fieldopslite.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.usecase.GetAuthConfigurationStatusUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.ObserveAuthSessionUseCase
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError
import com.harid.fieldopslite.feature.settings.domain.usecase.GetAppInfoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State holder for the Settings screen (`US4`, `FR-009`). */
@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val getAppInfo: GetAppInfoUseCase,
    private val observeAuthSession: ObserveAuthSessionUseCase,
    private val getAuthConfigurationStatus: GetAuthConfigurationStatusUseCase,
) : ViewModel() {
    private val appInfoOutcome = MutableStateFlow<AppOutcome<AppInfo, SettingsError>?>(null)

    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(appInfoOutcome, observeAuthSession()) { outcome, session ->
                when (outcome) {
                    null -> SettingsUiState.Loading
                    is AppOutcome.Failure -> SettingsUiState.Error(R.string.settings_error_message)
                    is AppOutcome.Success -> SettingsUiState.Content(
                        appInfo = outcome.value,
                        appearanceSummaryResId = R.string.settings_appearance_system,
                        accountStatus = mapAccountStatus(session),
                        syncPlaceholderAvailable = false,
                    )
                }
            }.collect { nextState ->
                _uiState.value = nextState
            }
        }
        loadSettings()
    }

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            SettingsUiEvent.Retry -> loadSettings()
            SettingsUiEvent.OpenAccount ->
                effectChannel.trySend(SettingsEffect.NavigateToAccount)
            SettingsUiEvent.OpenSyncStatusPlaceholder ->
                effectChannel.trySend(SettingsEffect.NavigateToSyncStatusPlaceholder)
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            appInfoOutcome.value = null
            appInfoOutcome.value = getAppInfo()
        }
    }

    private fun mapAccountStatus(session: AuthSession): AccountStatusUi = when (session) {
        is AuthSession.Authenticated -> AccountStatusUi.SignedIn(session.account.email)
        is AuthSession.SessionExpired -> AccountStatusUi.SessionExpired(session.email)
        AuthSession.Loading,
        AuthSession.Unauthenticated,
        -> if (getAuthConfigurationStatus()) {
            AccountStatusUi.SignedOutLocal
        } else {
            AccountStatusUi.Unconfigured
        }
    }
}
