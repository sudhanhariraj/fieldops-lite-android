package com.harid.fieldopslite.feature.task.data.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.task.data.datasource.TaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.mapper.PersistenceErrorMapper
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.repository.SyncScheduleTrigger
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

/** Single-source-of-truth local [TaskRepository] backed by [TaskLocalDataSource]. */
class RoomTaskRepository
@Inject
constructor(
    private val localDataSource: TaskLocalDataSource,
    private val idGenerator: IdGenerator,
    private val queryEvaluator: TaskQueryEvaluator,
    private val dispatcherProvider: DispatcherProvider,
    private val syncScheduleTrigger: SyncScheduleTrigger = SyncScheduleTrigger { },
) : TaskRepository {
    override fun observeTasks(
        ownerScope: OwnerScope,
        query: TaskQuery,
    ): Flow<AppOutcome<List<Task>, TaskError>> = localDataSource
        .observeActiveTasks(ownerScope)
        .map<List<Task>, AppOutcome<List<Task>, TaskError>> { tasks ->
            AppOutcome.Success(queryEvaluator.evaluate(tasks, ownerScope, query))
        }
        .flowOn(dispatcherProvider.default)
        .catch { throwable ->
            emit(AppOutcome.Failure(PersistenceErrorMapper.map(throwable)))
        }

    override fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<Task, TaskError>> = localDataSource
        .observeTaskById(ownerScope, taskId)
        .map<Task?, AppOutcome<Task, TaskError>> { task ->
            if (task != null) {
                AppOutcome.Success(task)
            } else {
                AppOutcome.Failure(TaskError.NotFound(taskId))
            }
        }
        .catch { throwable ->
            emit(AppOutcome.Failure(PersistenceErrorMapper.map(throwable)))
        }

    override suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): AppOutcome<Task, TaskError> = safeStorageCall {
        val task = localDataSource.getTaskById(ownerScope, taskId)
        if (task != null) {
            AppOutcome.Success(task)
        } else {
            AppOutcome.Failure(TaskError.NotFound(taskId))
        }
    }

    override suspend fun createTask(
        ownerScope: OwnerScope,
        task: Task,
    ): AppOutcome<Task, TaskError> = safeStorageCall {
        if (task.ownerScope != ownerScope) {
            return@safeStorageCall AppOutcome.Failure(TaskError.Validation.InvalidOwnerScope)
        }
        val persisted = localDataSource.createTaskAtomically(
            task = task,
            outboxOperationId = idGenerator.newId(),
        )
        scheduleIfAccount(ownerScope)
        AppOutcome.Success(persisted)
    }

    override suspend fun updateTask(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        transform: (Task) -> Task,
    ): AppOutcome<Task, TaskError> = safeStorageCall {
        val updated = localDataSource.updateTaskAtomically(
            ownerScope = ownerScope,
            taskId = taskId,
            updatedAt = updatedAt,
            outboxOperationId = idGenerator.newId(),
            transform = transform,
        )
        if (updated != null) {
            scheduleIfAccount(ownerScope)
            AppOutcome.Success(updated)
        } else {
            AppOutcome.Failure(TaskError.NotFound(taskId))
        }
    }

    override suspend fun deleteTask(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
    ): AppOutcome<Unit, TaskError> = safeStorageCall {
        val deleted = localDataSource.deleteTaskAtomically(
            ownerScope = ownerScope,
            taskId = taskId,
            deletedAt = deletedAt,
            outboxOperationId = idGenerator.newId(),
        )
        if (deleted) {
            scheduleIfAccount(ownerScope)
            AppOutcome.Success(Unit)
        } else {
            AppOutcome.Failure(TaskError.NotFound(taskId))
        }
    }

    private fun scheduleIfAccount(ownerScope: OwnerScope) {
        if (ownerScope is OwnerScope.Account) {
            syncScheduleTrigger.scheduleSyncForAccount(ownerScope)
        }
    }

    private suspend inline fun <T> safeStorageCall(
        crossinline block: suspend () -> AppOutcome<T, TaskError>,
    ): AppOutcome<T, TaskError> = try {
        block()
    } catch (throwable: Throwable) {
        AppOutcome.Failure(PersistenceErrorMapper.map(throwable))
    }
}
