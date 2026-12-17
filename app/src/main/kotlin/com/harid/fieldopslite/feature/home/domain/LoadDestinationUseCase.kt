package com.harid.fieldopslite.feature.home.domain

import com.harid.fieldopslite.core.common.AppOutcome
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Loads a foundation destination and reports availability as a user-safe [AppOutcome]. */
class LoadDestinationUseCase
@Inject
constructor(
    private val repository: DestinationRepository,
) {
    operator fun invoke(
        destination: FoundationDestination,
    ): Flow<AppOutcome<FoundationDestination, FoundationError>> = repository.loadDestination(destination)
}
