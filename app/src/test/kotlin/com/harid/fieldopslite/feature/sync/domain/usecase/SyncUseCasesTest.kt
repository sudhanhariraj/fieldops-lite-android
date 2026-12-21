package com.harid.fieldopslite.feature.sync.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class SyncUseCasesTest {
    private val repository = FakeSyncRepository()

    @Test
    fun `FR-008 FR-014 US1 US3 use cases observe summary, trigger sync, and schedule background sync`() = runTest {
        val observeSummary = ObserveSyncSummaryUseCase(repository)
        val requestSync = RequestForegroundSyncUseCase(repository)
        val scheduleSync = ScheduleBackgroundSyncUseCase(repository)
        val observeConflicts = ObserveConflictsUseCase(repository)

        val accountSummary = SyncStateSummary(
            ownerScope = OwnerScope.Account("uid-1"),
            status = SyncStatus.SYNCED,
            pendingCount = 0,
            conflictedCount = 0,
            lastSuccessfulSyncAt = Instant.parse("2026-12-21T10:00:00Z"),
            lastError = null,
            isSyncInProgress = false,
            isFirebaseConfigured = true,
        )
        repository.summaryFlow.value = accountSummary
        repository.nextSyncOutcome = AppOutcome.Success(
            SyncRunOutcome.Succeeded(pushedCount = 2, pulledCount = 1, conflictCount = 0),
        )

        observeSummary().test {
            assertEquals(accountSummary, awaitItem())
        }
        observeConflicts(OwnerScope.Account("uid-1")).test {
            assertEquals(AppOutcome.Success(emptyList<ConflictSnapshot>()), awaitItem())
        }

        val syncOutcome = requestSync()
        assertEquals(
            AppOutcome.Success(SyncRunOutcome.Succeeded(2, 1, 0)),
            syncOutcome,
        )
        assertEquals(1, repository.syncCalls)

        scheduleSync()
        assertEquals(1, repository.scheduleCalls)
    }
}
