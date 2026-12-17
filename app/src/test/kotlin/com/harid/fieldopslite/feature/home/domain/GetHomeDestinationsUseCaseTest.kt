package com.harid.fieldopslite.feature.home.domain

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GetHomeDestinationsUseCaseTest {
    @Test
    fun `FR-001 FR-002 US1 returns all three foundation destinations from repository`() = runTest {
        val fakeRepository = object : DestinationRepository {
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
        val useCase = GetHomeDestinationsUseCase(fakeRepository)

        useCase().test {
            assertEquals(
                listOf(
                    FoundationDestination.TASKS,
                    FoundationDestination.ACCOUNT,
                    FoundationDestination.SYNC_STATUS,
                ),
                awaitItem(),
            )
            awaitComplete()
        }
    }
}
