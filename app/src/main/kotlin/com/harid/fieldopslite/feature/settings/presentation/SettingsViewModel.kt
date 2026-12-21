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
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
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

/** State holder for the Settings screen (`US4`, `FR-008`, `FR-009`). */
@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val getAppInfo: GetAppInfoUseCase,
    private val observeAuthSession: ObserveAuthSessionUseCase,
    private val getAuthConfigurationStatus: GetAuthConfigurationStatusUseCase,
    private val observeSyncSummary: ObserveSyncSummaryUseCase,
) : ViewModel() {
    private val appInfoOutcome = MutableStateFlow<AppOutcome<AppInfo, SettingsError>?>(null)

    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(appInfoOutcome, observeAuthSession(), observeSyncSummary()) { outcome, session, syncSummary ->
                when (outcome) {
                    null -> SettingsUiState.Loading
                    is AppOutcome.Failure -> SettingsUiState.Error(R.string.settings_error_message)
                    is AppOutcome.Success -> SettingsUiState.Content(
                        appInfo = outcome.value,
                        appearanceSummaryResId = R.string.settings_appearance_system,
                        accountStatus = mapAccountStatus(session),
                        syncStatus = mapSyncStatus(syncSummary),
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

            SettingsUiEvent.OpenSyncStatus ->
                effectChannel.trySend(SettingsEffect.NavigateToSyncStatus)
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

    private fun mapSyncStatus(summary: SyncStateSummary): SyncStatusUi = when {
        !summary.isFirebaseConfigured -> SyncStatusUi.Unconfigured
        summary.status == SyncStatus.LOCAL_ONLY -> SyncStatusUi.LocalOnly
        summary.status == SyncStatus.SYNCING -> SyncStatusUi.Syncing
        summary.status == SyncStatus.CONFLICTED -> SyncStatusUi.Conflicted(summary.conflictedCount)
        summary.status == SyncStatus.FAILED -> SyncStatusUi.Failed
        summary.status == SyncStatus.PENDING -> SyncStatusUi.Pending(summary.pendingCount)
        else -> SyncStatusUi.Synced
    }
}
