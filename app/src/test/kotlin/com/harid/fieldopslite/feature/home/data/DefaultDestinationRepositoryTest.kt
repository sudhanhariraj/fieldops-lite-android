package com.harid.fieldopslite.feature.home.data

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DefaultDestinationRepositoryTest {
    @Test
    fun `FR-001 FR-002 observeHomeDestinations emits Tasks, Account, and Sync Status in order`() = runTest {
        val repository = DefaultDestinationRepository()

        repository.observeHomeDestinations().test {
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

    @Test
    fun `FR-002 FR-006 loadDestination emits Success outcome for every foundation destination`() = runTest {
        val repository = DefaultDestinationRepository()

        FoundationDestination.entries.forEach { destination ->
            repository.loadDestination(destination).test {
                assertEquals(AppOutcome.Success(destination), awaitItem())
                awaitComplete()
            }
        }
    }
}
