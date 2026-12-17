package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.data.FakeTaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskOutboxRepository
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskRepository
import com.harid.fieldopslite.feature.task.domain.FakeIdGenerator
import com.harid.fieldopslite.feature.task.domain.FakeTimeProvider
import com.harid.fieldopslite.feature.task.domain.TestDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingChange
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class OwnershipIsolationUseCaseTest {
    private val localDataSource = FakeTaskLocalDataSource()
    private val idGenerator = FakeIdGenerator("id")
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-12-17T08:00:00Z"))
    private val validator = TaskValidator()
    private val taskRepository = RoomTaskRepository(
        localDataSource,
        idGenerator,
        TaskQueryEvaluator(),
        TestDispatcherProvider(),
    )
    private val outboxRepository = RoomTaskOutboxRepository(localDataSource)

    private val createTask = CreateTaskUseCase(taskRepository, validator, timeProvider, idGenerator)
    private val updateTask = UpdateTaskUseCase(taskRepository, validator, timeProvider)
    private val deleteTask = DeleteTaskUseCase(taskRepository, validator, timeProvider)
    private val observeTasks = ObserveTasksUseCase(taskRepository, validator)
    private val getTaskById = GetTaskByIdUseCase(taskRepository, validator)
    private val observePendingChanges = ObservePendingChangesUseCase(outboxRepository, validator)

    private val accountA = OwnerScope.Account("user-a")
    private val accountB = OwnerScope.Account("user-b")

    @Test
    fun `FR-013 FR-014 US4 SC-003 DeviceLocal create edit and delete never generate outbox entries`() = runTest {
        val created = createTask(
            ownerScope = OwnerScope.DeviceLocal,
            draft = TaskDraft(title = "Local task", priority = TaskPriority.HIGH),
        ) as AppOutcome.Success

        timeProvider.advanceBySeconds(30)
        assertTrue(
            updateTask(
                ownerScope = OwnerScope.DeviceLocal,
                taskId = created.value.id,
                draft = TaskDraft(title = "Local edited", status = TaskStatus.IN_PROGRESS),
            ) is AppOutcome.Success,
        )

        val second = createTask(
            ownerScope = OwnerScope.DeviceLocal,
            draft = TaskDraft(title = "Local kept"),
        ) as AppOutcome.Success

        timeProvider.advanceBySeconds(30)
        assertTrue(deleteTask(OwnerScope.DeviceLocal, created.value.id) is AppOutcome.Success)

        val localTasks = (observeTasks(OwnerScope.DeviceLocal).first() as AppOutcome.Success).value
        assertEquals(listOf(second.value.id), localTasks.map { it.id })
        assertEquals(emptyList<PendingChange>(), localDataSource.snapshotAllPendingChanges())
        assertEquals(
            AppOutcome.Success(emptyList<PendingChange>()),
            observePendingChanges(OwnerScope.DeviceLocal).first(),
        )
    }

    @Test
    fun `FR-012 FR-015 FR-016 US4 SC-006 sign-in does not transfer DeviceLocal tasks and account switch retains all partitions`() = runTest {
        val localTask = (
            createTask(
                ownerScope = OwnerScope.DeviceLocal,
                draft = TaskDraft(title = "Pre-sign-in task"),
            ) as AppOutcome.Success
            ).value

        // User signs into Account A: DeviceLocal stays intact and never enters Account A or outbox
        val accountATasksBeforeCreate = (observeTasks(accountA).first() as AppOutcome.Success).value
        assertEquals(emptyList<Task>(), accountATasksBeforeCreate)
        assertEquals(emptyList<PendingChange>(), localDataSource.snapshotAllPendingChanges())

        val taskA = (
            createTask(
                ownerScope = accountA,
                draft = TaskDraft(title = "Account A task"),
            ) as AppOutcome.Success
            ).value

        // Account B becomes active: cannot see or mutate Account A or DeviceLocal tasks
        assertEquals(emptyList<Task>(), (observeTasks(accountB).first() as AppOutcome.Success).value)
        assertEquals(AppOutcome.Failure(TaskError.NotFound(taskA.id)), getTaskById(accountB, taskA.id))
        assertEquals(AppOutcome.Failure(TaskError.NotFound(localTask.id)), getTaskById(accountB, localTask.id))
        assertTrue(deleteTask(accountB, taskA.id) is AppOutcome.Failure)

        val taskB = (
            createTask(
                ownerScope = accountB,
                draft = TaskDraft(title = "Account B task"),
            ) as AppOutcome.Success
            ).value

        // Switch back to DeviceLocal (simulating logout) and back to Account A: all data & pending outbox retained
        val localAfterLogout = (observeTasks(OwnerScope.DeviceLocal).first() as AppOutcome.Success).value
        assertEquals(listOf(localTask), localAfterLogout)

        val accountAAfterSwitch = (observeTasks(accountA).first() as AppOutcome.Success).value
        assertEquals(listOf(taskA), accountAAfterSwitch)
        val accountBAfterSwitch = (observeTasks(accountB).first() as AppOutcome.Success).value
        assertEquals(listOf(taskB), accountBAfterSwitch)

        val pendingA = (observePendingChanges(accountA).first() as AppOutcome.Success).value
        val pendingB = (observePendingChanges(accountB).first() as AppOutcome.Success).value
        assertEquals(listOf(taskA.id), pendingA.map { it.taskId })
        assertEquals(listOf(taskB.id), pendingB.map { it.taskId })
    }
}
