package com.harid.fieldopslite.feature.home.presentation

/** User actions for a placeholder foundation destination. */
sealed interface PlaceholderDestinationUiEvent {
    data object Retry : PlaceholderDestinationUiEvent

    data object NavigateBack : PlaceholderDestinationUiEvent

    data object ReturnToHome : PlaceholderDestinationUiEvent
}
