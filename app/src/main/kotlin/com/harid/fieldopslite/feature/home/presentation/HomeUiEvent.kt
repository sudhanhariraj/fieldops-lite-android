package com.harid.fieldopslite.feature.home.presentation

/** User actions for the home screen. */
sealed interface HomeUiEvent {
    data object Refresh : HomeUiEvent
}
