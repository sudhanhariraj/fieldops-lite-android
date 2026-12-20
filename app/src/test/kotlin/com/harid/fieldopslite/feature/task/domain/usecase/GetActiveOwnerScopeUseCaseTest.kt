package com.harid.fieldopslite.feature.task.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GetActiveOwnerScopeUseCaseTest {
    @Test
    fun `FR-010 invoke observes active OwnerScope from OwnerScopeProvider`() = runTest {
        val fakeProvider = FakeOwnerScopeProvider(OwnerScope.DeviceLocal)
        val useCase = GetActiveOwnerScopeUseCase(fakeProvider)

        useCase().test {
            assertEquals(OwnerScope.DeviceLocal, awaitItem())
            fakeProvider.setScope(OwnerScope.Account("user-123"))
            assertEquals(OwnerScope.Account("user-123"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-010 current returns active OwnerScope synchronously`() {
        val fakeProvider = FakeOwnerScopeProvider(OwnerScope.DeviceLocal)
        val useCase = GetActiveOwnerScopeUseCase(fakeProvider)

        assertEquals(OwnerScope.DeviceLocal, useCase.current())
    }

    private class FakeOwnerScopeProvider(
        initialScope: OwnerScope,
    ) : OwnerScopeProvider {
        private val scopeFlow = MutableStateFlow(initialScope)

        fun setScope(scope: OwnerScope) {
            scopeFlow.value = scope
        }

        override fun observeActiveOwnerScope(): Flow<OwnerScope> = scopeFlow

        override fun currentOwnerScope(): OwnerScope = scopeFlow.value
    }
}
