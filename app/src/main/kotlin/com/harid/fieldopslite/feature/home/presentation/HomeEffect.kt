package com.harid.fieldopslite.feature.home.presentation

import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** One-off navigation effects emitted by [HomeViewModel]. */
sealed interface HomeEffect {
    data class NavigateTo(val destination: FoundationDestination) : HomeEffect
}
