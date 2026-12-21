package com.harid.fieldopslite.feature.task.presentation.dashboard

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveDashboardSummaryUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveTasksUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val repository = FakeTaskRepository()
    private val syncRepository = FakeSyncRepository()
    private val validator = TaskValidator()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-18T12:00:00Z"))
    private val ownerScopeProvider = object : OwnerScopeProvider {
        override fun observeActiveOwnerScope(): Flow<OwnerScope> = flowOf(OwnerScope.DeviceLocal)

        override fun currentOwnerScope(): OwnerScope = OwnerScope.DeviceLocal
    }

    private fun createViewModel(): DashboardViewModel = DashboardViewModel(
        getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
        observeDashboardSummary = ObserveDashboardSummaryUseCase(
            observeTasksUseCase = ObserveTasksUseCase(repository, validator),
            taskQueryEvaluator = TaskQueryEvaluator(),
            timeProvider = timeProvider,
        ),
        updateTaskStatus = UpdateTaskStatusUseCase(repository, validator, timeProvider),
        observeSyncSummary = ObserveSyncSummaryUseCase(syncRepository),
    )

    @Test
    fun `FR-008 US3 syncBadge reflects live sync status transitions`() = runTest {
        val viewModel = createViewModel()
        viewModel.syncBadge.test {
            assertEquals(DashboardSyncBadgeUi.OfflineReady, awaitItem())
            syncRepository.summaryFlow.value = SyncStateSummary(
                ownerScope = OwnerScope.Account("uid-1"),
                status = SyncStatus.PENDING,
                pendingCount = 2,
                conflictedCount = 0,
                lastSuccessfulSyncAt = null,
                lastError = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
            )
            assertEquals(DashboardSyncBadgeUi.Pending(2), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-001 FR-005 US1 emits Empty when zero tasks exist`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            assertEquals(DashboardUiState.Empty, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-001 US1 SC-002 emits Content with counts and upcoming tasks`() = runTest {
        repository.seed(
            Task(
                id = "t-1",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Inspect meter",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 17),
                createdAt = Instant.parse("2026-12-10T00:00:00Z"),
                updatedAt = Instant.parse("2026-12-10T00:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
        )
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            val content = awaitItem() as DashboardUiState.Content
            assertEquals(1, content.summary.totalCount)
            assertEquals(1, content.summary.todoCount)
            assertEquals(0, content.summary.inProgressCount)
            assertEquals(0, content.summary.completedCount)
            assertEquals(1, content.summary.overdueCount)
            assertEquals(1, content.summary.upcomingTasks.size)
            assertTrue(content.summary.upcomingTasks.first().isOverdue)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-005 US1 emits Error and recovers on Retry`() = runTest {
        repository.forcedError = TaskError.StorageFailure
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            assertEquals(DashboardUiState.Error(R.string.dashboard_error_message), awaitItem())

            repository.forcedError = null
            viewModel.onEvent(DashboardUiEvent.Retry)
            advanceUntilIdle()
            assertEquals(DashboardUiState.Empty, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-001 US1 emits navigation effects for quick create, view all, and open task`() = runTest {
        val viewModel = createViewModel()

        viewModel.effects.test {
            viewModel.onEvent(DashboardUiEvent.CreateTaskClicked)
            assertEquals(DashboardEffect.NavigateToCreateTask, awaitItem())

            viewModel.onEvent(DashboardUiEvent.ViewAllTasksClicked)
            assertEquals(DashboardEffect.NavigateToTaskList, awaitItem())

            viewModel.onEvent(DashboardUiEvent.OpenTaskClicked("t-42"))
            assertEquals(DashboardEffect.NavigateToTaskDetail("t-42"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-002 US1 ChangeTaskStatus updates status and emits ShowMessage on storage failure`() = runTest {
        repository.seed(
            Task(
                id = "t-1",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Inspect meter",
                description = "",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 17),
                createdAt = Instant.parse("2026-12-10T00:00:00Z"),
                updatedAt = Instant.parse("2026-12-10T00:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
        )
        val viewModel = createViewModel()

        viewModel.effects.test {
            viewModel.onEvent(DashboardUiEvent.ChangeTaskStatus("t-1", TaskStatus.IN_PROGRESS))
            advanceUntilIdle()
            assertEquals(TaskStatus.IN_PROGRESS, repository.snapshotAll().single().status)

            repository.forcedError = TaskError.StorageFailure
            viewModel.onEvent(DashboardUiEvent.ChangeTaskStatus("t-1", TaskStatus.COMPLETED))
            advanceUntilIdle()
            assertEquals(DashboardEffect.ShowMessage(R.string.error_storage_failure), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
