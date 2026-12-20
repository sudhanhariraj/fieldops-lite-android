package com.harid.fieldopslite.feature.home.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.home.domain.DestinationRepository
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import com.harid.fieldopslite.feature.home.domain.FoundationError
import com.harid.fieldopslite.feature.home.domain.LoadDestinationUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class PlaceholderDestinationViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    @Test
    fun `FR-002 US1 emits Loading then Content when destination loads successfully`() = runTest {
        val viewModel = PlaceholderDestinationViewModel(
            destination = FoundationDestination.SYNC_STATUS,
            loadDestination = LoadDestinationUseCase(
                FakeDestinationRepository { AppOutcome.Success(it) },
            ),
        )

        viewModel.uiState.test {
            assertEquals(PlaceholderDestinationUiState.Loading, awaitItem())
            assertEquals(PlaceholderDestinationUiState.Content(FoundationDestination.SYNC_STATUS), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-004 FR-006 US3 SC-004 emits Unavailable on Failure and Retry recovers in place without navigation effects`() = runTest {
        var shouldFail = true
        val repository = FakeDestinationRepository { destination ->
            if (shouldFail) {
                AppOutcome.Failure(FoundationError.DestinationUnavailable(destination))
            } else {
                AppOutcome.Success(destination)
            }
        }
        val viewModel = PlaceholderDestinationViewModel(
            destination = FoundationDestination.ACCOUNT,
            loadDestination = LoadDestinationUseCase(repository),
        )

        viewModel.effects.test {
            viewModel.uiState.test {
                assertEquals(PlaceholderDestinationUiState.Loading, awaitItem())
                assertEquals(
                    PlaceholderDestinationUiState.Unavailable(R.string.destination_unavailable_message),
                    awaitItem(),
                )

                shouldFail = false
                viewModel.onEvent(PlaceholderDestinationUiEvent.Retry)
                assertEquals(
                    PlaceholderDestinationUiState.Content(FoundationDestination.ACCOUNT),
                    awaitItem(),
                )
                cancelAndIgnoreRemainingEvents()
            }
            expectNoEvents()
        }
    }

    @Test
    fun `FR-002 FR-004 US3 NavigateBack and ReturnToHome emit corresponding one-off effects`() = runTest {
        val viewModel = PlaceholderDestinationViewModel(
            destination = FoundationDestination.SYNC_STATUS,
            loadDestination = LoadDestinationUseCase(
                FakeDestinationRepository { AppOutcome.Success(it) },
            ),
        )

        viewModel.effects.test {
            viewModel.onEvent(PlaceholderDestinationUiEvent.NavigateBack)
            assertEquals(PlaceholderDestinationEffect.NavigateBack, awaitItem())

            viewModel.onEvent(PlaceholderDestinationUiEvent.ReturnToHome)
            assertEquals(PlaceholderDestinationEffect.ReturnToHome, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeDestinationRepository(
        private val loader: (FoundationDestination) -> AppOutcome<FoundationDestination, FoundationError>,
    ) : DestinationRepository {
        override fun observeHomeDestinations(): Flow<List<FoundationDestination>> = flowOf(emptyList())

        override fun loadDestination(
            destination: FoundationDestination,
        ): Flow<AppOutcome<FoundationDestination, FoundationError>> = flow {
            emit(loader(destination))
        }
    }
}
