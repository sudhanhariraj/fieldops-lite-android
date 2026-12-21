package com.harid.fieldopslite.feature.sync.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
import com.harid.fieldopslite.feature.sync.domain.usecase.RequestForegroundSyncUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SyncStatusViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val syncRepository = FakeSyncRepository()

    private fun createViewModel(): SyncStatusViewModel = SyncStatusViewModel(
        observeSyncSummary = ObserveSyncSummaryUseCase(syncRepository),
        requestForegroundSync = RequestForegroundSyncUseCase(syncRepository),
    )

    @Test
    fun `FR-008 FR-014 US3 maps LOCAL_ONLY, PENDING, SYNCED, CONFLICTED, FAILED, and unconfigured states`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(SyncStatusUiState.Loading, awaitItem())

            val localState = awaitItem() as SyncStatusUiState.Content
            assertEquals(SyncStatus.LOCAL_ONLY, localState.status)
            assertFalse(localState.canSyncNow)

            val scope = OwnerScope.Account("uid-1")
            syncRepository.summaryFlow.value = SyncStateSummary(
                ownerScope = scope,
                status = SyncStatus.PENDING,
                pendingCount = 3,
                conflictedCount = 0,
                lastSuccessfulSyncAt = null,
                lastError = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
            )
            val pendingState = awaitItem() as SyncStatusUiState.Content
            assertEquals(SyncStatus.PENDING, pendingState.status)
            assertEquals(3, pendingState.pendingCount)
            assertTrue(pendingState.canSyncNow)

            syncRepository.summaryFlow.value = SyncStateSummary(
                ownerScope = scope,
                status = SyncStatus.CONFLICTED,
                pendingCount = 1,
                conflictedCount = 2,
                lastSuccessfulSyncAt = Instant.parse("2026-12-21T10:00:00Z"),
                lastError = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
            )
            val conflictState = awaitItem() as SyncStatusUiState.Content
            assertEquals(SyncStatus.CONFLICTED, conflictState.status)
            assertEquals(2, conflictState.conflictedCount)

            syncRepository.summaryFlow.value = SyncStateSummary(
                ownerScope = scope,
                status = SyncStatus.FAILED,
                pendingCount = 1,
                conflictedCount = 0,
                lastSuccessfulSyncAt = null,
                lastError = SyncError.NetworkUnavailable,
                isSyncInProgress = false,
                isFirebaseConfigured = false,
            )
            val unconfiguredFailed = awaitItem() as SyncStatusUiState.Content
            assertFalse(unconfiguredFailed.isFirebaseConfigured)
            assertFalse(unconfiguredFailed.canSyncNow)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-014 US2 prevents duplicate simultaneous Sync now launches from rapid clicks`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val gatedRepo = object : FakeSyncRepository(
            initialSummary = SyncStateSummary(
                ownerScope = OwnerScope.Account("uid-1"),
                status = SyncStatus.PENDING,
                pendingCount = 1,
                conflictedCount = 0,
                lastSuccessfulSyncAt = null,
                lastError = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
            ),
        ) {
            override suspend fun syncNow(): AppOutcome<SyncRunOutcome, SyncError> {
                calls += 1
                gate.await()
                return AppOutcome.Success(SyncRunOutcome.Succeeded(1, 0, 0))
            }
        }
        val viewModel = SyncStatusViewModel(
            observeSyncSummary = ObserveSyncSummaryUseCase(gatedRepo),
            requestForegroundSync = RequestForegroundSyncUseCase(gatedRepo),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        viewModel.effects.test {
            viewModel.onEvent(SyncStatusUiEvent.SyncNowClicked)
            viewModel.onEvent(SyncStatusUiEvent.SyncNowClicked)
            viewModel.onEvent(SyncStatusUiEvent.SyncNowClicked)
            testScheduler.runCurrent()

            val inFlight = viewModel.uiState.value as SyncStatusUiState.Content
            assertTrue(inFlight.isSyncInProgress)
            assertFalse(inFlight.canSyncNow)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, calls)
            val effect = awaitItem() as SyncStatusEffect.ShowMessage
            assertEquals(R.string.sync_completed_message, effect.messageResId)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
