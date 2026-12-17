package com.harid.fieldopslite.feature.home.domain

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Streams the foundation destinations displayed on the Home screen. */
class GetHomeDestinationsUseCase
@Inject
constructor(
    private val repository: DestinationRepository,
) {
    operator fun invoke(): Flow<List<FoundationDestination>> = repository.observeHomeDestinations()
}
