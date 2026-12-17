package com.harid.fieldopslite.feature.home.presentation

import androidx.annotation.StringRes
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** UI states for a placeholder foundation destination. */
sealed interface PlaceholderDestinationUiState {
    data object Loading : PlaceholderDestinationUiState

    data class Content(val destination: FoundationDestination) : PlaceholderDestinationUiState

    data class Unavailable(
        @param:StringRes val messageResId: Int,
    ) : PlaceholderDestinationUiState
}
