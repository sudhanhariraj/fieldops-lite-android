package com.harid.fieldopslite.feature.task.presentation.detail

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.sync.domain.FakeConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.comparison.ConflictDiffCalculator
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictUseCase
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.usecase.DeleteTaskUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveTaskByIdUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.navigation.TaskDetailKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
class TaskDetailViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val repository = FakeTaskRepository()
    private val conflictRepository = FakeConflictResolutionRepository()
    private val validator = TaskValidator()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-18T12:00:00Z"))
    private val scopeFlow = kotlinx.coroutines.flow.MutableStateFlow<OwnerScope>(OwnerScope.DeviceLocal)
    private val ownerScopeProvider = object : OwnerScopeProvider {
        override fun observeActiveOwnerScope(): Flow<OwnerScope> = scopeFlow

        override fun currentOwnerScope(): OwnerScope = scopeFlow.value
    }

    private fun createViewModel(taskId: String = "task-1"): TaskDetailViewModel = TaskDetailViewModel(
        navKey = TaskDetailKey(taskId),
        getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
        observeTaskById = ObserveTaskByIdUseCase(repository, validator),
        observeConflict = ObserveConflictUseCase(conflictRepository, ConflictDiffCalculator()),
        updateTaskStatus = UpdateTaskStatusUseCase(repository, validator, timeProvider),
        deleteTask = DeleteTaskUseCase(repository, validator, timeProvider),
        timeProvider = timeProvider,
    )

    private fun sampleTask(
        id: String = "task-1",
        status: TaskStatus = TaskStatus.TODO,
        title: String = "Check transformer",
    ): Task = Task(
        id = id,
        ownerScope = OwnerScope.DeviceLocal,
        title = title,
        description = "Inspect oil level",
        priority = TaskPriority.HIGH,
        status = status,
        dueDate = LocalDate.of(2026, 12, 22),
        createdAt = Instant.parse("2026-12-10T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-11T10:30:00Z"),
        deletedAt = null,
        revision = 1L,
    )

    @Test
    fun `FR-008 US2 emits task details and reflects live changes while open`() = runTest {
        val initial = sampleTask()
        repository.seed(initial)
        val viewModel = createViewModel("task-1")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            val first = awaitItem() as TaskDetailUiState.Content
            assertEquals("Check transformer", first.task.title)
            assertEquals("Inspect oil level", first.task.description)
            assertEquals(TaskStatus.TODO, first.task.status)
            assertEquals(TaskPriority.HIGH, first.task.priority)
            assertEquals("2026-12-22", first.task.dueDateText)

            repository.seed(initial.copy(title = "Updated transformer"))
            val updated = awaitItem() as TaskDetailUiState.Content
            assertEquals("Updated transformer", updated.task.title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-003 FR-010 US2 ChangeStatus updates status via UpdateTaskStatusUseCase`() = runTest {
        repository.seed(sampleTask())
        val viewModel = createViewModel("task-1")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            assertEquals(TaskStatus.TODO, (awaitItem() as TaskDetailUiState.Content).task.status)

            viewModel.onEvent(TaskDetailUiEvent.ChangeStatus(TaskStatus.COMPLETED))
            advanceUntilIdle()

            val updated = expectMostRecentItem() as TaskDetailUiState.Content
            assertEquals(TaskStatus.COMPLETED, updated.task.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-007 US2 delete requires confirmation and deletes on confirm`() = runTest {
        repository.seed(sampleTask())
        val viewModel = createViewModel("task-1")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            assertFalse((awaitItem() as TaskDetailUiState.Content).showDeleteConfirmation)

            viewModel.onEvent(TaskDetailUiEvent.RequestDelete)
            assertTrue((awaitItem() as TaskDetailUiState.Content).showDeleteConfirmation)

            viewModel.onEvent(TaskDetailUiEvent.DismissDeleteConfirmation)
            assertFalse((awaitItem() as TaskDetailUiState.Content).showDeleteConfirmation)
            assertEquals(1, repository.snapshotAll().count { it.deletedAt == null })

            viewModel.onEvent(TaskDetailUiEvent.RequestDelete)
            assertTrue((awaitItem() as TaskDetailUiState.Content).showDeleteConfirmation)

            viewModel.effects.test {
                viewModel.onEvent(TaskDetailUiEvent.ConfirmDelete)
                advanceUntilIdle()
                assertEquals(TaskDetailEffect.DeletedAndNavigateBack, awaitItem())
                assertEquals(0, repository.snapshotAll().count { it.deletedAt == null })
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-005 US2 emits NotFound when task missing and Error with Retry on StorageFailure`() = runTest {
        repository.forcedError = TaskError.StorageFailure
        val viewModel = createViewModel("missing-id")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            assertEquals(TaskDetailUiState.Error(R.string.task_detail_error_message), awaitItem())

            repository.forcedError = null
            viewModel.onEvent(TaskDetailUiEvent.Retry)
            advanceUntilIdle()
            assertEquals(TaskDetailUiState.NotFound(R.string.task_detail_not_found_message), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-003 US2 emits navigation effects for Edit and Back`() = runTest {
        val viewModel = createViewModel("task-9")

        viewModel.effects.test {
            viewModel.onEvent(TaskDetailUiEvent.EditClicked)
            assertEquals(TaskDetailEffect.NavigateToEdit("task-9"), awaitItem())

            viewModel.onEvent(TaskDetailUiEvent.NavigateBackClicked)
            assertEquals(TaskDetailEffect.NavigateBack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-004 US4 marks isOverdue true only when incomplete and dueDate is before today`() = runTest {
        val pastDueTodo = sampleTask().copy(
            dueDate = LocalDate.of(2026, 12, 17),
            status = TaskStatus.TODO,
        )
        repository.seed(pastDueTodo)
        val viewModel = createViewModel("task-1")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            val todoState = awaitItem() as TaskDetailUiState.Content
            assertTrue(todoState.task.isOverdue)

            repository.seed(pastDueTodo.copy(status = TaskStatus.COMPLETED))
            val completedState = awaitItem() as TaskDetailUiState.Content
            assertFalse(completedState.task.isOverdue)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-006 US4 surfaces conflict state and routes to ConflictResolution on ResolveConflictClicked`() = runTest {
        val account = OwnerScope.Account("uid-1")
        scopeFlow.value = account
        val t0 = Instant.parse("2026-12-20T09:00:00Z")
        repository.seed(sampleTask().copy(ownerScope = account))
        conflictRepository.putConflict(
            ConflictSnapshot(
                conflictId = "c-1",
                ownerScope = account,
                taskId = "task-1",
                localTask = sampleTask().copy(ownerScope = account),
                remoteRecord = RemoteTaskRecord(
                    sampleTask().copy(ownerScope = account, title = "Remote title", revision = 2L),
                    t0,
                    "op-r",
                ),
                detectedAt = t0,
            ),
        )

        val viewModel = createViewModel("task-1")

        viewModel.uiState.test {
            assertEquals(TaskDetailUiState.Loading, awaitItem())
            val content = awaitItem() as TaskDetailUiState.Content
            assertTrue(content.isConflicted)
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.effects.test {
            viewModel.onEvent(TaskDetailUiEvent.ResolveConflictClicked)
            assertEquals(TaskDetailEffect.NavigateToConflict("task-1"), awaitItem())
        }
    }
}
