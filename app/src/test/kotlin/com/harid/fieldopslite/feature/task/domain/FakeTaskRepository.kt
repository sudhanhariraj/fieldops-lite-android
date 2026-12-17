package com.harid.fieldopslite.feature.task.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** Hand-written in-memory fake [TaskRepository] for fast domain unit tests. */
class FakeTaskRepository : TaskRepository {
    private val tasksFlow = MutableStateFlow<List<Task>>(emptyList())
    private val queryEvaluator = TaskQueryEvaluator()

    var forcedError: TaskError? = null

    fun snapshotAll(): List<Task> = tasksFlow.value

    fun seed(vararg tasks: Task) {
        tasksFlow.value = tasks.toList()
    }

    override fun observeTasks(
        ownerScope: OwnerScope,
        query: TaskQuery,
    ): Flow<AppOutcome<List<Task>, TaskError>> = tasksFlow.map { tasks ->
        forcedError?.let { return@map AppOutcome.Failure(it) }
        AppOutcome.Success(queryEvaluator.evaluate(tasks, ownerScope, query))
    }

    override fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<Task, TaskError>> = tasksFlow.map { tasks ->
        forcedError?.let { return@map AppOutcome.Failure(it) }
        val found = tasks.firstOrNull {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        if (found != null) AppOutcome.Success(found) else AppOutcome.Failure(TaskError.NotFound(taskId))
    }

    override suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): AppOutcome<Task, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        val found = tasksFlow.value.firstOrNull {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        return if (found != null) AppOutcome.Success(found) else AppOutcome.Failure(TaskError.NotFound(taskId))
    }

    override suspend fun createTask(
        ownerScope: OwnerScope,
        task: Task,
    ): AppOutcome<Task, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        tasksFlow.value = tasksFlow.value + task
        return AppOutcome.Success(task)
    }

    override suspend fun updateTask(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        transform: (Task) -> Task,
    ): AppOutcome<Task, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        val current = tasksFlow.value
        val index = current.indexOfFirst {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        if (index < 0) return AppOutcome.Failure(TaskError.NotFound(taskId))
        val updated = transform(current[index]).copy(updatedAt = updatedAt)
        tasksFlow.value = current.toMutableList().apply { set(index, updated) }
        return AppOutcome.Success(updated)
    }

    override suspend fun deleteTask(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
    ): AppOutcome<Unit, TaskError> {
        forcedError?.let { return AppOutcome.Failure(it) }
        val current = tasksFlow.value
        val index = current.indexOfFirst {
            it.ownerScope == ownerScope && it.id == taskId && it.deletedAt == null
        }
        if (index < 0) return AppOutcome.Failure(TaskError.NotFound(taskId))
        val tombstoned = current[index].copy(updatedAt = deletedAt, deletedAt = deletedAt)
        tasksFlow.value = current.toMutableList().apply { set(index, tombstoned) }
        return AppOutcome.Success(Unit)
    }
}
