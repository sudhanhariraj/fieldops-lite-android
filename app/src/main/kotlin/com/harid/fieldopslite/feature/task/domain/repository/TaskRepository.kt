package com.harid.fieldopslite.feature.task.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** Pure Kotlin repository contract for owner-scoped local task storage. */
interface TaskRepository {
    /** Emits active (non-deleted) tasks matching [query] strictly for [ownerScope]. */
    fun observeTasks(
        ownerScope: OwnerScope,
        query: TaskQuery = TaskQuery(),
    ): Flow<AppOutcome<List<Task>, TaskError>>

    /** Emits a single active task by [taskId] within [ownerScope], or [TaskError.NotFound]. */
    fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<Task, TaskError>>

    /** Reads a single active task once within [ownerScope]. */
    suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): AppOutcome<Task, TaskError>

    /** Persists a validated new [task] and (for Account scope only) its atomic CREATE intent. */
    suspend fun createTask(
        ownerScope: OwnerScope,
        task: Task,
    ): AppOutcome<Task, TaskError>

    /**
     * Atomically updates an existing active task within [ownerScope] using [transform]
     * and (for Account scope only) reconciles its pending UPDATE intent.
     */
    suspend fun updateTask(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        transform: (Task) -> Task,
    ): AppOutcome<Task, TaskError>

    /**
     * Atomically soft-deletes an active task within [ownerScope] with a [deletedAt] tombstone
     * and (for Account scope only) reconciles pending outbox intents.
     */
    suspend fun deleteTask(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
    ): AppOutcome<Unit, TaskError>
}
