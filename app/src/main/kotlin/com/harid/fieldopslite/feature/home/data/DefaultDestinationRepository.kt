package com.harid.fieldopslite.feature.home.data

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.home.domain.DestinationRepository
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import com.harid.fieldopslite.feature.home.domain.FoundationError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** In-memory repository supplying the foundation shell's placeholder destinations. */
class DefaultDestinationRepository
@Inject
constructor() : DestinationRepository {
    override fun observeHomeDestinations(): Flow<List<FoundationDestination>> = flowOf(
        listOf(
            FoundationDestination.TASKS,
            FoundationDestination.ACCOUNT,
            FoundationDestination.SYNC_STATUS,
        ),
    )

    override fun loadDestination(
        destination: FoundationDestination,
    ): Flow<AppOutcome<FoundationDestination, FoundationError>> = flowOf(AppOutcome.Success(destination))
}
