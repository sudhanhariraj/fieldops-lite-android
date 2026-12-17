# Domain & Local Persistence Contracts (Feature 002)

**Feature**: `002-domain-local-persistence` | **Date**: 2026-12-17

All domain contracts are pure Kotlin (no Android, Room, Compose, Hilt-runtime, serialization, or Firebase types).

---

## 1. Core Pure-Kotlin Abstractions (`core/common/`)

```kotlin
package com.harid.fieldopslite.core.common

interface TimeProvider {
    fun now(): Instant
}

interface IdGenerator {
    fun newId(): String
}
```

*(Implemented in `core/common` / data DI for production using `Instant.now()` and `UUID.randomUUID().toString()`, and faked deterministically in tests.)*

---

## 2. Domain Repository Contracts (`feature/task/domain/repository/`)

### `TaskRepository`
Single source of truth for owner-scoped local task reads and atomic local mutations.

```kotlin
interface TaskRepository {
    /** Emits active (non-deleted) tasks matching [query] strictly for [ownerScope]. */
    fun observeTasks(
        ownerScope: OwnerScope,
        query: TaskQuery = TaskQuery(),
    ): Flow<AppOutcome<List<Task>, TaskError>>

    /** Emits a single active (non-deleted) task by [taskId] strictly within [ownerScope], or NotFound. */
    fun observeTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<Task, TaskError>>

    /** Reads a single active task once within [ownerScope]. */
    suspend fun getTaskById(
        ownerScope: OwnerScope,
        taskId: String,
    ): AppOutcome<Task, TaskError>

    /** Persists a validated new task and (for Account scope only) its atomic CREATE outbox intent. */
    suspend fun createTask(
        ownerScope: OwnerScope,
        task: Task,
    ): AppOutcome<Task, TaskError>

    /**
     * Atomically updates an existing active task within [ownerScope] using [transform]
     * and (for Account scope only) coalesces/records its UPDATE outbox intent.
     */
    suspend fun updateTask(
        ownerScope: OwnerScope,
        taskId: String,
        updatedAt: Instant,
        transform: (Task) -> Task,
    ): AppOutcome<Task, TaskError>

    /**
     * Atomically soft-deletes an active task within [ownerScope] by recording a [deletedAt] tombstone
     * and (for Account scope only) reconciling pending outbox intents.
     */
    suspend fun deleteTask(
        ownerScope: OwnerScope,
        taskId: String,
        deletedAt: Instant,
    ): AppOutcome<Unit, TaskError>
}
```

### `TaskOutboxRepository`
Provides read/observation access to owner-scoped pending outbox operations and sync metadata (consumed by Features 006–007 and verified by Feature 002 tests).

```kotlin
interface TaskOutboxRepository {
    /** Observes ordered pending changes strictly for [ownerScope]. Always emits emptyList() for DeviceLocal. */
    fun observePendingChanges(ownerScope: OwnerScope): Flow<AppOutcome<List<PendingChange>, TaskError>>

    /** Reads ordered pending changes once strictly for [ownerScope]. Always returns emptyList() for DeviceLocal. */
    suspend fun getPendingChanges(ownerScope: OwnerScope): AppOutcome<List<PendingChange>, TaskError>

    /** Reads per-account sync metadata; returns null for DeviceLocal or uninitialized accounts. */
    suspend fun getSyncMetadata(ownerScope: OwnerScope): AppOutcome<SyncMetadata?, TaskError>

    /** Updates per-account sync metadata; rejects DeviceLocal with Validation/InvalidOwnerScope or no-ops safely per contract. */
    suspend fun saveSyncMetadata(metadata: SyncMetadata): AppOutcome<SyncMetadata, TaskError>
}
```

---

## 3. Domain Validation & Query Contracts (`feature/task/domain/validation/`, `query/`)

### `TaskValidator`
Pure-Kotlin validator executed inside domain use cases (`FR-005`):
- `validateOwnerScope(ownerScope: OwnerScope): AppOutcome<OwnerScope, TaskError>`
  - `DeviceLocal` → valid
  - `Account(id)` → trims `id`; rejects blank or control characters with `TaskError.Validation.InvalidOwnerScope`
- `validateDraft(draft: TaskDraft): AppOutcome<ValidatedTaskInput, TaskError>`
  - Trims `title`; rejects empty with `BlankTitle`; rejects `codePointCount > 120` with `TitleTooLong(120, actual)`
  - Trims `description`; rejects `codePointCount > 2000` with `DescriptionTooLong(2000, actual)`
- `validateRawInput(raw: TaskRawInput): AppOutcome<ValidatedTaskInput, TaskError>`
  - Parses & validates `priority` (`LOW`/`MEDIUM`/`HIGH`), `status` (`TODO`/`IN_PROGRESS`/`COMPLETED`), optional ISO-8601 `dueDate` (`LocalDate.parse`, strict `YYYY-MM-DD`), plus title & description rules.
- `validateRevision(revision: Long): AppOutcome<Long, TaskError>`
  - Rejects `< 0L` with `TaskError.Validation.InvalidRevision(revision)`.

### `TaskQueryEvaluator`
Pure-Kotlin deterministic filter + sort engine (`FR-006`):
- Excludes any task with `deletedAt != null`.
- Filters by `ownerScope` (defensive check alongside storage-level scope).
- Filters by trimmed `searchQuery` (case-insensitive substring in `title` OR `description`).
- Filters by `statuses` (when non-empty) and `priorities` (when non-empty).
- Sorts by `sortBy` + effective `SortDirection` with null `dueDate` ALWAYS last and deterministic tie-breaking down to `id ASC`.

---

## 4. Domain Use Cases (`feature/task/domain/usecase/`)

Each use case has `@Inject constructor(...)` and `operator fun invoke(...)`:
1. `ObserveTasksUseCase(taskRepository, taskValidator)` → `operator fun invoke(ownerScope: OwnerScope, query: TaskQuery = TaskQuery()): Flow<AppOutcome<List<Task>, TaskError>>`
2. `ObserveTaskByIdUseCase(taskRepository, taskValidator)` → `operator fun invoke(ownerScope: OwnerScope, taskId: String): Flow<AppOutcome<Task, TaskError>>`
3. `GetTaskByIdUseCase(taskRepository, taskValidator)` → `suspend operator fun invoke(ownerScope: OwnerScope, taskId: String): AppOutcome<Task, TaskError>`
4. `CreateTaskUseCase(taskRepository, taskValidator, timeProvider, idGenerator)` → `suspend operator fun invoke(ownerScope: OwnerScope, draft: TaskDraft): AppOutcome<Task, TaskError>` (plus overload or `CreateTaskFromRawInputUseCase` / `validateRawInput` support for raw unvalidated inputs)
5. `UpdateTaskUseCase(taskRepository, taskValidator, timeProvider)` → `suspend operator fun invoke(ownerScope: OwnerScope, taskId: String, draft: TaskDraft): AppOutcome<Task, TaskError>`
6. `UpdateTaskStatusUseCase(taskRepository, taskValidator, timeProvider)` → `suspend operator fun invoke(ownerScope: OwnerScope, taskId: String, newStatus: TaskStatus): AppOutcome<Task, TaskError>`
7. `DeleteTaskUseCase(taskRepository, taskValidator, timeProvider)` → `suspend operator fun invoke(ownerScope: OwnerScope, taskId: String): AppOutcome<Unit, TaskError>`
8. `ObservePendingChangesUseCase(outboxRepository, taskValidator)` → `operator fun invoke(ownerScope: OwnerScope): Flow<AppOutcome<List<PendingChange>, TaskError>>`

---

## 5. Data-Layer Local Data Source Contract (`feature/task/data/datasource/`)

`TaskLocalDataSource` sits between `RoomTaskRepository` / `RoomTaskOutboxRepository` and Room DAOs so repositories can be unit-tested with an in-memory fake `TaskLocalDataSource` (JUnit 5) while `RoomTaskLocalDataSource` is verified against real Room SQLite (`androidTest`):

- `observeActiveTasks(ownerScope: OwnerScope): Flow<List<Task>>`
- `observeTaskById(ownerScope: OwnerScope, taskId: String): Flow<Task?>`
- `getTaskById(ownerScope: OwnerScope, taskId: String): Task?`
- `createTaskAtomically(task: Task, pendingChange: PendingChange?)` (runs inside `withTransaction`; asserts `pendingChange == null` when `task.ownerScope is OwnerScope.DeviceLocal`)
- `updateTaskAtomically(ownerScope: OwnerScope, taskId: String, updatedAt: Instant, transform: (Task) -> Task, outboxOpId: String, now: Instant): Task?` (loads active task, applies `transform`, saves task, reconciles `pending_changes` only if `ownerScope is OwnerScope.Account`)
- `deleteTaskAtomically(ownerScope: OwnerScope, taskId: String, deletedAt: Instant, outboxOpId: String): Boolean` (sets `deletedAt` tombstone + updates `updatedAt`, reconciles `pending_changes` only if `ownerScope is OwnerScope.Account`)
- `observePendingChanges(ownerScope: OwnerScope): Flow<List<PendingChange>>`
- `getPendingChanges(ownerScope: OwnerScope): List<PendingChange>`
- `getSyncMetadata(ownerScope: OwnerScope.Account): SyncMetadata?`
- `saveSyncMetadata(metadata: SyncMetadata): SyncMetadata`
