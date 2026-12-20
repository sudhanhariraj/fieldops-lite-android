package com.harid.fieldopslite.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.settings.domain.usecase.GetAppInfoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State holder for the Settings screen (`US4`, `FR-009`). */
@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val getAppInfo: GetAppInfoUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    init {
        loadSettings()
    }

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            SettingsUiEvent.Retry -> loadSettings()
            SettingsUiEvent.OpenAccountPlaceholder ->
                effectChannel.trySend(SettingsEffect.NavigateToAccountPlaceholder)
            SettingsUiEvent.OpenSyncStatusPlaceholder ->
                effectChannel.trySend(SettingsEffect.NavigateToSyncStatusPlaceholder)
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            _uiState.value = SettingsUiState.Loading
            _uiState.value = when (val outcome = getAppInfo()) {
                is AppOutcome.Success -> SettingsUiState.Content(
                    appInfo = outcome.value,
                    appearanceSummaryResId = R.string.settings_appearance_system,
                    accountPlaceholderAvailable = false,
                    syncPlaceholderAvailable = false,
                )
                is AppOutcome.Failure -> SettingsUiState.Error(R.string.settings_error_message)
            }
        }
    }
}
