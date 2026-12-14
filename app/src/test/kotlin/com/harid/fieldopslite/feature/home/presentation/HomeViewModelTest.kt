package com.harid.fieldopslite.feature.home.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.home.domain.GetHomeStatusUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HomeViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    @Test
    fun `initial state emits Loading then Content when subscribed`() = runTest {
        val viewModel = HomeViewModel(GetHomeStatusUseCase())

        viewModel.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            assertEquals(HomeUiState.Content(isReady = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
