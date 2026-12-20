package com.harid.fieldopslite.feature.task.presentation.form

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.usecase.CreateTaskUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetTaskByIdUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import com.harid.fieldopslite.navigation.TaskFormKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TaskFormViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val repository = FakeTaskRepository()
    private val validator = TaskValidator()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-18T12:00:00Z"))
    private val idGenerator = FakeIdGenerator("task")
    private val ownerScopeProvider = object : OwnerScopeProvider {
        override fun observeActiveOwnerScope(): Flow<OwnerScope> = flowOf(OwnerScope.DeviceLocal)

        override fun currentOwnerScope(): OwnerScope = OwnerScope.DeviceLocal
    }

    private fun createViewModel(taskId: String? = null): TaskFormViewModel = TaskFormViewModel(
        navKey = TaskFormKey(taskId),
        getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
        getTaskById = GetTaskByIdUseCase(repository, validator),
        createTask = CreateTaskUseCase(repository, validator, timeProvider, idGenerator),
        updateTask = UpdateTaskUseCase(repository, validator, timeProvider),
        timeProvider = timeProvider,
    )

    @Test
    fun `FR-006 FR-010 US2 Create mode delegates validation to CreateTaskUseCase and surfaces field errors`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(TaskFormUiEvent.TitleChanged("   "))
        viewModel.onEvent(TaskFormUiEvent.SaveClicked)
        advanceUntilIdle()
        assertEquals(UiText.Resource(R.string.error_blank_title), viewModel.uiState.value.titleError)

        viewModel.onEvent(TaskFormUiEvent.TitleChanged("a".repeat(125)))
        viewModel.onEvent(TaskFormUiEvent.SaveClicked)
        advanceUntilIdle()
        assertEquals(
            UiText.Resource(R.string.error_title_too_long, listOf(120, 125)),
            viewModel.uiState.value.titleError,
        )

        viewModel.onEvent(TaskFormUiEvent.TitleChanged("Valid title"))
        viewModel.onEvent(TaskFormUiEvent.DescriptionChanged("b".repeat(2005)))
        viewModel.onEvent(TaskFormUiEvent.SaveClicked)
        advanceUntilIdle()
        assertEquals(
            UiText.Resource(R.string.error_description_too_long, listOf(2000, 2005)),
            viewModel.uiState.value.descriptionError,
        )
        assertEquals(0, repository.snapshotAll().size)
    }

    @Test
    fun `FR-003 US2 SC-001 Create mode persists valid task and navigates back`() = runTest {
        val viewModel = createViewModel()

        viewModel.effects.test {
            viewModel.onEvent(TaskFormUiEvent.TitleChanged("  Replace fuse  "))
            viewModel.onEvent(TaskFormUiEvent.DescriptionChanged("Panel B"))
            viewModel.onEvent(TaskFormUiEvent.PriorityChanged(TaskPriority.HIGH))
            viewModel.onEvent(TaskFormUiEvent.StatusChanged(TaskStatus.IN_PROGRESS))
            viewModel.onEvent(TaskFormUiEvent.DueDateChanged(LocalDate.of(2026, 12, 24)))
            viewModel.onEvent(TaskFormUiEvent.SaveClicked)
            advanceUntilIdle()

            assertEquals(TaskFormEffect.SavedAndNavigateBack("task-1"), awaitItem())
            val saved = repository.snapshotAll().single()
            assertEquals("Replace fuse", saved.title)
            assertEquals(TaskPriority.HIGH, saved.priority)
            assertEquals(TaskStatus.IN_PROGRESS, saved.status)
            assertEquals(LocalDate.of(2026, 12, 24), saved.dueDate)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-003 US2 Edit mode pre-populates existing task and saves updates`() = runTest {
        repository.seed(
            Task(
                id = "t-edit",
                ownerScope = OwnerScope.DeviceLocal,
                title = "Old title",
                description = "Old desc",
                priority = TaskPriority.LOW,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 20),
                createdAt = Instant.parse("2026-12-10T00:00:00Z"),
                updatedAt = Instant.parse("2026-12-10T00:00:00Z"),
                deletedAt = null,
                revision = 0L,
            ),
        )
        val viewModel = createViewModel("t-edit")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Old title", viewModel.uiState.value.title)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)

        viewModel.effects.test {
            viewModel.onEvent(TaskFormUiEvent.TitleChanged("New title"))
            assertTrue(viewModel.uiState.value.hasUnsavedChanges)
            viewModel.onEvent(TaskFormUiEvent.SaveClicked)
            advanceUntilIdle()

            assertEquals(TaskFormEffect.SavedAndNavigateBack("t-edit"), awaitItem())
            assertEquals("New title", repository.snapshotAll().single().title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-006 US2 unsaved-changes guard prompts only when dirty and honors stay vs discard`() = runTest {
        val viewModel = createViewModel()

        viewModel.effects.test {
            // Clean form navigates back immediately without dialog
            viewModel.onEvent(TaskFormUiEvent.RequestNavigateBack)
            assertFalse(viewModel.uiState.value.showDiscardDialog)
            assertEquals(TaskFormEffect.NavigateBack, awaitItem())

            // Dirty form prompts dialog
            viewModel.onEvent(TaskFormUiEvent.TitleChanged("Draft"))
            assertTrue(viewModel.uiState.value.hasUnsavedChanges)
            viewModel.onEvent(TaskFormUiEvent.RequestNavigateBack)
            assertTrue(viewModel.uiState.value.showDiscardDialog)
            expectNoEvents()

            // Stay keeps editing
            viewModel.onEvent(TaskFormUiEvent.DismissDiscardDialog)
            assertFalse(viewModel.uiState.value.showDiscardDialog)
            expectNoEvents()

            // Confirm discard navigates back
            viewModel.onEvent(TaskFormUiEvent.RequestNavigateBack)
            assertTrue(viewModel.uiState.value.showDiscardDialog)
            viewModel.onEvent(TaskFormUiEvent.ConfirmDiscardAndNavigateBack)
            assertFalse(viewModel.uiState.value.showDiscardDialog)
            assertEquals(TaskFormEffect.NavigateBack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-005 US2 Edit mode exposes loadError when task missing and clears titleError on input`() = runTest {
        val viewModel = createViewModel("missing-id")
        advanceUntilIdle()

        assertEquals(R.string.task_form_load_error, viewModel.uiState.value.loadErrorResId)

        val createVm = createViewModel()
        createVm.onEvent(TaskFormUiEvent.SaveClicked)
        advanceUntilIdle()
        assertEquals(UiText.Resource(R.string.error_blank_title), createVm.uiState.value.titleError)

        createVm.onEvent(TaskFormUiEvent.TitleChanged("Fixed"))
        assertNull(createVm.uiState.value.titleError)
    }

    @Test
    fun `FR-006 US3 populates referenceDate deterministically from injected TimeProvider`() {
        val viewModel = createViewModel()
        assertEquals(LocalDate.of(2026, 12, 18), viewModel.uiState.value.referenceDate)
    }
}
