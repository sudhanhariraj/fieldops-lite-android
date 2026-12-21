package com.harid.fieldopslite.feature.sync.domain.usecase

import app.cash.turbine.test
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.sync.domain.FakeConflictResolutionRepository
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.comparison.ConflictDiffCalculator
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class ConflictResolutionUseCasesTest {
    private val authRepository = FakeAuthRepository(
        initialSession = AuthSession.Authenticated(AccountIdentity("uid-1", "tech@example.com")),
    )
    private val conflictRepository = FakeConflictResolutionRepository()
    private val syncRepository = FakeSyncRepository()
    private val diffCalculator = ConflictDiffCalculator()
    private val taskValidator = TaskValidator()

    private val account = OwnerScope.Account("uid-1")
    private val t0 = Instant.parse("2026-12-21T08:00:00Z")
    private val t1 = Instant.parse("2026-12-21T09:00:00Z")

    private fun activeSnapshot() = ConflictSnapshot(
        conflictId = "c-1",
        ownerScope = account,
        taskId = "t-1",
        localTask = Task(
            id = "t-1",
            ownerScope = account,
            title = "Local title",
            description = "Local desc",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = null,
            createdAt = t0,
            updatedAt = t1,
            deletedAt = null,
            revision = 1L,
        ),
        remoteRecord = RemoteTaskRecord(
            task = Task(
                id = "t-1",
                ownerScope = account,
                title = "Remote title",
                description = "Local desc",
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.TODO,
                dueDate = null,
                createdAt = t0,
                updatedAt = t1,
                deletedAt = null,
                revision = 2L,
            ),
            serverUpdatedAt = t1,
            lastOperationId = "op-remote",
        ),
        detectedAt = t1,
    )

    @Test
    fun `FR-001 US1 observe conflict emits inspection with diff for owning account`() = runTest {
        conflictRepository.putConflict(activeSnapshot())
        val observe = ObserveConflictUseCase(conflictRepository, diffCalculator)

        observe(account, "t-1").test {
            val outcome = awaitItem() as AppOutcome.Success
            val inspection = outcome.value!!
            assertEquals("t-1", inspection.snapshot.taskId)
            assertEquals(ConflictDeletionPosture.ACTIVE_BOTH, inspection.diff.posture)
            assertTrue(ConflictField.TITLE in inspection.diff.differingFields)
        }
    }

    @Test
    fun `FR-002 FR-003 US2 manual resolve validates draft and schedules background sync`() = runTest {
        conflictRepository.putConflict(activeSnapshot())
        val resolve = ResolveConflictUseCase(authRepository, taskValidator, conflictRepository, syncRepository)

        val badOutcome = resolve(
            taskId = "t-1",
            choice = ConflictResolutionChoice.ManualResolve(
                TaskDraft(
                    title = "   ",
                    description = "",
                    priority = TaskPriority.MEDIUM,
                    status = TaskStatus.TODO,
                    dueDate = null,
                ),
            ),
        )
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.Validation(TaskError.Validation.BlankTitle)),
            badOutcome,
        )
        assertEquals(0, conflictRepository.recordedResolutions.size)

        val validOutcome = resolve(
            taskId = "t-1",
            choice = ConflictResolutionChoice.ManualResolve(
                TaskDraft(
                    title = "  Merged title  ",
                    description = "Combined notes",
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = null,
                ),
            ),
        )
        assertTrue(validOutcome is AppOutcome.Success)
        assertEquals(1, syncRepository.scheduleCalls)
        val savedChoice = conflictRepository.recordedResolutions.single().third as ConflictResolutionChoice.ManualResolve
        assertEquals("Merged title", savedChoice.draft.title)
    }

    @Test
    fun `FR-005 US2 accept remote clears conflict without scheduling push`() = runTest {
        conflictRepository.putConflict(activeSnapshot())
        val resolve = ResolveConflictUseCase(authRepository, taskValidator, conflictRepository, syncRepository)

        val outcome = resolve(taskId = "t-1", choice = ConflictResolutionChoice.AcceptRemote)

        assertTrue(outcome is AppOutcome.Success)
        assertEquals(0, syncRepository.scheduleCalls)
    }

    @Test
    fun `FR-008 US3 blocks resolution when unauthenticated or session expired`() = runTest {
        conflictRepository.putConflict(activeSnapshot())
        val resolve = ResolveConflictUseCase(authRepository, taskValidator, conflictRepository, syncRepository)

        authRepository.setSession(AuthSession.Unauthenticated)
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.Unauthenticated),
            resolve("t-1", ConflictResolutionChoice.KeepLocal),
        )

        authRepository.setSession(AuthSession.SessionExpired("tech@example.com"))
        assertEquals(
            AppOutcome.Failure(ConflictResolutionError.SessionExpired),
            resolve("t-1", ConflictResolutionChoice.KeepLocal),
        )
        assertEquals(0, conflictRepository.recordedResolutions.size)
    }
}
