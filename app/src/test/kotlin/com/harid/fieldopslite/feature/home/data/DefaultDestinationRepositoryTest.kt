package com.harid.fieldopslite.feature.home.data

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DefaultDestinationRepositoryTest {
    @Test
    fun `FR-009 observeHomeDestinations emits Account and Sync Status in order`() = runTest {
        val repository = DefaultDestinationRepository()

        repository.observeHomeDestinations().test {
            assertEquals(
                listOf(
                    FoundationDestination.ACCOUNT,
                    FoundationDestination.SYNC_STATUS,
                ),
                awaitItem(),
            )
            awaitComplete()
        }
    }

    @Test
    fun `FR-009 loadDestination emits Success outcome for every placeholder destination`() = runTest {
        val repository = DefaultDestinationRepository()

        FoundationDestination.entries.forEach { destination ->
            repository.loadDestination(destination).test {
                assertEquals(AppOutcome.Success(destination), awaitItem())
                awaitComplete()
            }
        }
    }
}
