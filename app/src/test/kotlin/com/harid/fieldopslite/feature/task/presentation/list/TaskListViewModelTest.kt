package com.harid.fieldopslite.feature.task.presentation.list

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveTasksUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TaskListViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val repository = FakeTaskRepository()
    private val validator = TaskValidator()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-18T12:00:00Z"))
    private val ownerScopeProvider = object : OwnerScopeProvider {
        override fun observeActiveOwnerScope(): Flow<OwnerScope> = flowOf(OwnerScope.DeviceLocal)

        override fun currentOwnerScope(): OwnerScope = OwnerScope.DeviceLocal
    }

    private fun createViewModel(): TaskListViewModel = TaskListViewModel(
        getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
        observeTasks = ObserveTasksUseCase(repository, validator),
        updateTaskStatus = UpdateTaskStatusUseCase(repository, validator, timeProvider),
        timeProvider = timeProvider,
    )

    private fun seedSampleTasks() {
        repository.seed(
            Task(
                id = "t-1",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Inspect water pump",
                description = "Check pressure gauge",
                priority = TaskPriority.HIGH,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 20),
                createdAt = Instant.parse("2026-12-10T09:00:00Z"),
                updatedAt = Instant.parse("2026-12-10T09:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
            Task(
                id = "t-2",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Calibrate meter",
                description = "North substation",
                priority = TaskPriority.LOW,
                status = TaskStatus.COMPLETED,
                dueDate = LocalDate.of(2026, 12, 16),
                createdAt = Instant.parse("2026-12-12T09:00:00Z"),
                updatedAt = Instant.parse("2026-12-12T09:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
            Task(
                id = "t-3",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Replace valve seal",
                description = "Water pump bypass",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.IN_PROGRESS,
                dueDate = LocalDate.of(2026, 12, 19),
                createdAt = Instant.parse("2026-12-11T09:00:00Z"),
                updatedAt = Instant.parse("2026-12-11T09:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
        )
    }

    @Test
    fun `FR-002 FR-004 FR-010 US3 SC-003 delegates search filter and sort to ObserveTasksUseCase`() = runTest {
        seedSampleTasks()
        val viewModel = createViewModel()

        viewModel.uiState.test {
            // Initial Loading -> All 3 sorted newest created first
            val initial = expectMostRecentItem()
            if (initial.isLoading) {
                advanceUntilIdle()
            }
            val loaded = expectMostRecentItem()
            assertFalse(loaded.isLoading)
            assertEquals(listOf("t-2", "t-3", "t-1"), loaded.tasks.map { it.id })

            // Search matches title OR description
            viewModel.onEvent(TaskListUiEvent.SearchQueryChanged("pump"))
            advanceUntilIdle()
            val searched = expectMostRecentItem()
            assertEquals(listOf("t-3", "t-1"), searched.tasks.map { it.id })
            assertTrue(searched.hasAnyFilterOrSearch)

            // Filter by status + sort by due date earliest
            viewModel.onEvent(TaskListUiEvent.ToggleStatusFilter(TaskStatus.TODO))
            viewModel.onEvent(TaskListUiEvent.SelectSort(TaskSortOption.DUE_DATE, SortDirection.ASCENDING))
            advanceUntilIdle()
            val filtered = expectMostRecentItem()
            assertEquals(listOf("t-1"), filtered.tasks.map { it.id })

            // No matching results + clear criteria
            viewModel.onEvent(TaskListUiEvent.TogglePriorityFilter(TaskPriority.LOW))
            advanceUntilIdle()
            val noResults = expectMostRecentItem()
            assertTrue(noResults.tasks.isEmpty())
            assertTrue(noResults.hasAnyFilterOrSearch)

            viewModel.onEvent(TaskListUiEvent.ClearCriteria)
            advanceUntilIdle()
            val cleared = expectMostRecentItem()
            assertFalse(cleared.hasAnyFilterOrSearch)
            assertEquals(3, cleared.tasks.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-003 FR-005 US3 ChangeTaskStatus and Error Retry work cleanly`() = runTest {
        seedSampleTasks()
        val viewModel = createViewModel()

        viewModel.uiState.test {
            advanceUntilIdle()
            val initial = expectMostRecentItem()
            assertFalse(initial.isLoading)

            viewModel.onEvent(TaskListUiEvent.ChangeTaskStatus("t-1", TaskStatus.COMPLETED))
            advanceUntilIdle()
            assertEquals(TaskStatus.COMPLETED, repository.snapshotAll().first { it.id == "t-1" }.status)

            repository.forcedError = TaskError.StorageFailure
            viewModel.onEvent(TaskListUiEvent.Retry)
            advanceUntilIdle()
            assertEquals(R.string.task_list_error_message, expectMostRecentItem().errorMessageResId)

            repository.forcedError = null
            viewModel.onEvent(TaskListUiEvent.Retry)
            advanceUntilIdle()
            assertEquals(null, expectMostRecentItem().errorMessageResId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-002 US3 emits navigation effects for OpenTask and CreateTask`() = runTest {
        val viewModel = createViewModel()

        viewModel.effects.test {
            viewModel.onEvent(TaskListUiEvent.OpenTaskClicked("t-7"))
            assertEquals(TaskListEffect.NavigateToTaskDetail("t-7"), awaitItem())

            viewModel.onEvent(TaskListUiEvent.CreateTaskClicked)
            assertEquals(TaskListEffect.NavigateToCreateTask, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
