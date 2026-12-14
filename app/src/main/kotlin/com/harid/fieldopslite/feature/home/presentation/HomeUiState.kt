package com.harid.fieldopslite.feature.home.presentation

/** UI states for the home screen. */
sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Content(
        val isReady: Boolean,
    ) : HomeUiState
}
