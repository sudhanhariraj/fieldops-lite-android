package com.harid.fieldopslite.feature.home.domain

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LoadDestinationUseCaseTest {
    @Test
    fun `FR-002 US1 emits Success outcome when destination is available`() = runTest {
        val fakeRepository = FakeLoadDestinationRepository(
            result = AppOutcome.Success(FoundationDestination.SYNC_STATUS),
        )
        val useCase = LoadDestinationUseCase(fakeRepository)

        useCase(FoundationDestination.SYNC_STATUS).test {
            assertEquals(AppOutcome.Success(FoundationDestination.SYNC_STATUS), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `FR-004 FR-006 US3 emits safe Failure outcome when destination is unavailable`() = runTest {
        val expectedError = FoundationError.DestinationUnavailable(FoundationDestination.ACCOUNT)
        val fakeRepository = FakeLoadDestinationRepository(
            result = AppOutcome.Failure(expectedError),
        )
        val useCase = LoadDestinationUseCase(fakeRepository)

        useCase(FoundationDestination.ACCOUNT).test {
            assertEquals(AppOutcome.Failure(expectedError), awaitItem())
            awaitComplete()
        }
    }

    private class FakeLoadDestinationRepository(
        private val result: AppOutcome<FoundationDestination, FoundationError>,
    ) : DestinationRepository {
        override fun observeHomeDestinations(): Flow<List<FoundationDestination>> = flowOf(emptyList())

        override fun loadDestination(
            destination: FoundationDestination,
        ): Flow<AppOutcome<FoundationDestination, FoundationError>> = flowOf(result)
    }
}
