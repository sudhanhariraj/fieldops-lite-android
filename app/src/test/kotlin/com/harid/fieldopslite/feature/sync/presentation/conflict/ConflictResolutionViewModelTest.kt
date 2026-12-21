package com.harid.fieldopslite.feature.sync.presentation.conflict

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.domain.FakeConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.comparison.ConflictDiffCalculator
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictUseCase
import com.harid.fieldopslite.feature.sync.domain.usecase.ResolveConflictUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import com.harid.fieldopslite.navigation.ConflictResolutionKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ConflictResolutionViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val account = OwnerScope.Account("uid-1")
    private val authRepository = FakeAuthRepository(
        initialSession = AuthSession.Authenticated(AccountIdentity("uid-1", "tech@example.com")),
    )
    private val scopeFlow = MutableStateFlow<OwnerScope>(account)
    private val ownerScopeProvider = object : OwnerScopeProvider {
        override fun observeActiveOwnerScope(): Flow<OwnerScope> = scopeFlow

        override fun currentOwnerScope(): OwnerScope = scopeFlow.value
    }
    private val conflictRepository = FakeConflictResolutionRepository()
    private val syncRepository = FakeSyncRepository()
    private val t0 = Instant.parse("2026-12-20T08:00:00Z")
    private val t1 = Instant.parse("2026-12-21T09:30:00Z")

    private fun createViewModel(taskId: String = "t-1"): ConflictResolutionViewModel = ConflictResolutionViewModel(
        navKey = ConflictResolutionKey(taskId),
        getActiveOwnerScope = GetActiveOwnerScopeUseCase(ownerScopeProvider),
        observeConflict = ObserveConflictUseCase(conflictRepository, ConflictDiffCalculator()),
        resolveConflict = ResolveConflictUseCase(
            authRepository = authRepository,
            taskValidator = TaskValidator(),
            conflictResolutionRepository = conflictRepository,
            syncRepository = syncRepository,
        ),
    )

    private fun activeSnapshot(
        taskId: String = "t-1",
        remoteDeletedAt: Instant? = null,
    ) = ConflictSnapshot(
        conflictId = "c-$taskId",
        ownerScope = account,
        taskId = taskId,
        localTask = Task(
            id = taskId,
            ownerScope = account,
            title = "Local work",
            description = "Local notes",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = LocalDate.of(2026, 12, 30),
            createdAt = t0,
            updatedAt = t1,
            deletedAt = null,
            revision = 1L,
        ),
        remoteRecord = RemoteTaskRecord(
            task = Task(
                id = taskId,
                ownerScope = account,
                title = "Remote work",
                description = "Local notes",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = LocalDate.of(2026, 12, 31),
                createdAt = t0,
                updatedAt = t1,
                deletedAt = remoteDeletedAt,
                revision = 3L,
            ),
            serverUpdatedAt = t1,
            lastOperationId = "op-remote-3",
        ),
        detectedAt = t1,
    )

    @Test
    fun `FR-001 US1 emits diff fields and revision context then returns safely on NavigateBack without resolving`() = runTest {
        conflictRepository.putConflict(activeSnapshot("t-1"))
        val viewModel = createViewModel("t-1")

        viewModel.uiState.test {
            assertEquals(ConflictResolutionUiState.Loading, awaitItem())
            val content = awaitItem() as ConflictResolutionUiState.Content
            assertEquals(ConflictDeletionPosture.ACTIVE_BOTH, content.posture)
            assertEquals("v1", content.localRevisionText)
            assertEquals("v3", content.remoteRevisionText)
            assertTrue(
                content.fieldComparisons.first { it.field == ConflictField.TITLE }.isDifferent,
            )
            assertEquals(
                false,
                content.fieldComparisons.first { it.field == ConflictField.DESCRIPTION }.isDifferent,
            )
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.effects.test {
            viewModel.onEvent(ConflictResolutionUiEvent.NavigateBackClicked)
            assertEquals(ConflictResolutionEffect.NavigateBack, awaitItem())
        }
        assertEquals(0, conflictRepository.recordedResolutions.size)
    }

    @Test
    fun `FR-002 FR-003 US2 KeepLocal and ManualResolve validate input, save atomically, and emit completion effect`() = runTest {
        conflictRepository.putConflict(activeSnapshot("t-manual"))
        val viewModel = createViewModel("t-manual")

        viewModel.uiState.test {
            assertEquals(ConflictResolutionUiState.Loading, awaitItem())
            awaitItem() as ConflictResolutionUiState.Content

            viewModel.onEvent(ConflictResolutionUiEvent.StartManualResolveClicked)
            val editing = awaitItem() as ConflictResolutionUiState.Content
            assertTrue(editing.manualDraft.isEditing)
            assertEquals("Local work", editing.manualDraft.title)

            viewModel.onEvent(ConflictResolutionUiEvent.ManualTitleChanged("   "))
            awaitItem()
            viewModel.onEvent(ConflictResolutionUiEvent.SubmitManualResolveClicked)
            val submitting = awaitItem() as ConflictResolutionUiState.Content
            assertTrue(submitting.isSubmitting)
            advanceUntilIdle()
            val invalid = awaitItem() as ConflictResolutionUiState.Content
            assertNotNull(invalid.manualDraft.titleErrorResId)
            assertEquals(0, conflictRepository.recordedResolutions.size)

            viewModel.onEvent(ConflictResolutionUiEvent.ManualTitleChanged("Resolved work"))
            awaitItem()
            viewModel.onEvent(ConflictResolutionUiEvent.SubmitManualResolveClicked)
            advanceUntilIdle()
            cancelAndIgnoreRemainingEvents()
        }

        val resolvedChoice = conflictRepository.recordedResolutions.single().third as ConflictResolutionChoice.ManualResolve
        assertEquals("Resolved work", resolvedChoice.draft.title)
        assertEquals(1, syncRepository.scheduleCalls)
    }

    @Test
    fun `FR-004 US2 remote deletion posture triggers SaveAsNewTask with expected effect`() = runTest {
        conflictRepository.putConflict(activeSnapshot("t-rdel", remoteDeletedAt = t1))
        val viewModel = createViewModel("t-rdel")

        viewModel.uiState.test {
            assertEquals(ConflictResolutionUiState.Loading, awaitItem())
            val content = awaitItem() as ConflictResolutionUiState.Content
            assertEquals(ConflictDeletionPosture.REMOTE_DELETED, content.posture)
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.effects.test {
            viewModel.onEvent(ConflictResolutionUiEvent.SaveAsNewTaskClicked)
            val effect = awaitItem() as ConflictResolutionEffect.ResolvedAndNavigateBack
            assertEquals(R.string.conflict_resolved_new_task_message, effect.messageResId)
        }
        assertTrue(conflictRepository.recordedResolutions.single().third is ConflictResolutionChoice.SaveAsNewTask)
    }
}
