package com.harid.fieldopslite.feature.home.presentation

/** One-off navigation effects emitted by [PlaceholderDestinationViewModel]. */
sealed interface PlaceholderDestinationEffect {
    data object NavigateBack : PlaceholderDestinationEffect

    data object ReturnToHome : PlaceholderDestinationEffect
}
