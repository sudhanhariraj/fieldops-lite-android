package com.harid.fieldopslite.feature.home.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.home.domain.DestinationRepository
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import com.harid.fieldopslite.feature.home.domain.FoundationError
import com.harid.fieldopslite.feature.home.domain.GetHomeDestinationsUseCase
import com.harid.fieldopslite.feature.home.domain.GetHomeStatusUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HomeViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    @Test
    fun `FR-001 FR-002 US1 initial state emits Loading then Content with all destinations`() = runTest {
        val repository = FakeDestinationRepository()
        val viewModel = HomeViewModel(
            getHomeStatus = GetHomeStatusUseCase(),
            getHomeDestinations = GetHomeDestinationsUseCase(repository),
        )

        viewModel.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            assertEquals(
                HomeUiState.Content(
                    isReady = true,
                    destinations = listOf(
                        FoundationDestination.TASKS,
                        FoundationDestination.ACCOUNT,
                        FoundationDestination.SYNC_STATUS,
                    ),
                ),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-001 emits Empty when repository returns no destinations`() = runTest {
        val repository = FakeDestinationRepository(destinations = emptyList())
        val viewModel = HomeViewModel(
            getHomeStatus = GetHomeStatusUseCase(),
            getHomeDestinations = GetHomeDestinationsUseCase(repository),
        )

        viewModel.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            assertEquals(HomeUiState.Empty, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-006 emits safe Error state and Retry recovers to Content`() = runTest {
        var shouldFail = true
        val repository = object : DestinationRepository {
            override fun observeHomeDestinations(): Flow<List<FoundationDestination>> = flow {
                if (shouldFail) {
                    error("Simulated failure")
                }
                emit(listOf(FoundationDestination.TASKS))
            }

            override fun loadDestination(
                destination: FoundationDestination,
            ): Flow<AppOutcome<FoundationDestination, FoundationError>> = flowOf(AppOutcome.Success(destination))
        }
        val viewModel = HomeViewModel(
            getHomeStatus = GetHomeStatusUseCase(),
            getHomeDestinations = GetHomeDestinationsUseCase(repository),
        )

        viewModel.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            assertEquals(HomeUiState.Error(R.string.home_error_message), awaitItem())

            shouldFail = false
            viewModel.onEvent(HomeUiEvent.Retry)
            assertEquals(
                HomeUiState.Content(
                    isReady = true,
                    destinations = listOf(FoundationDestination.TASKS),
                ),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-002 US1 OpenDestination emits NavigateTo one-off effect`() = runTest {
        val viewModel = HomeViewModel(
            getHomeStatus = GetHomeStatusUseCase(),
            getHomeDestinations = GetHomeDestinationsUseCase(FakeDestinationRepository()),
        )

        viewModel.effects.test {
            viewModel.onEvent(HomeUiEvent.OpenDestination(FoundationDestination.SYNC_STATUS))
            assertEquals(HomeEffect.NavigateTo(FoundationDestination.SYNC_STATUS), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeDestinationRepository(
        private val destinations: List<FoundationDestination> = listOf(
            FoundationDestination.TASKS,
            FoundationDestination.ACCOUNT,
            FoundationDestination.SYNC_STATUS,
        ),
    ) : DestinationRepository {
        override fun observeHomeDestinations(): Flow<List<FoundationDestination>> = flowOf(destinations)

        override fun loadDestination(
            destination: FoundationDestination,
        ): Flow<AppOutcome<FoundationDestination, FoundationError>> = flowOf(AppOutcome.Success(destination))
    }
}
