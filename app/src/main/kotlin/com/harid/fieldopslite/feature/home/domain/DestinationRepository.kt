package com.harid.fieldopslite.feature.home.domain

import com.harid.fieldopslite.core.common.AppOutcome
import kotlinx.coroutines.flow.Flow

/** Provides foundation destination availability and metadata to domain use cases. */
interface DestinationRepository {
    fun observeHomeDestinations(): Flow<List<FoundationDestination>>

    fun loadDestination(
        destination: FoundationDestination,
    ): Flow<AppOutcome<FoundationDestination, FoundationError>>
}
