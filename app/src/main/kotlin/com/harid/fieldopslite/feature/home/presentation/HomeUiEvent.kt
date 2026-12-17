package com.harid.fieldopslite.feature.home.presentation

import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** User actions for the home screen. */
sealed interface HomeUiEvent {
    data object Refresh : HomeUiEvent

    data object Retry : HomeUiEvent

    data class OpenDestination(val destination: FoundationDestination) : HomeUiEvent
}
