package com.harid.fieldopslite.feature.home.domain

/** Domain-safe failures exposed by the foundation shell without framework exception leakage. */
sealed interface FoundationError {
    data class DestinationUnavailable(val destination: FoundationDestination) : FoundationError

    data object UnexpectedFailure : FoundationError
}
