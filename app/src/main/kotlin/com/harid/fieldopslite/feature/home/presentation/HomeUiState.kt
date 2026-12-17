package com.harid.fieldopslite.feature.home.presentation

import androidx.annotation.StringRes
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** UI states for the home screen. */
sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Content(
        val isReady: Boolean,
        val destinations: List<FoundationDestination> = emptyList(),
    ) : HomeUiState

    data object Empty : HomeUiState

    data class Error(
        @param:StringRes val messageResId: Int,
    ) : HomeUiState
}
