# Data Model & Contracts: Feature 009 — Conflict Resolution and Reliability

## 1. Pure-Kotlin Domain Models (`feature/sync/domain/model/ConflictResolutionModels.kt`)

### `ConflictField` (`enum`)
- `TITLE`
- `DESCRIPTION`
- `PRIORITY`
- `STATUS`
- `DUE_DATE`
- `DELETION_STATE`

### `ConflictDeletionPosture` (`enum`)
- `ACTIVE_BOTH` (`localTask.deletedAt == null && remoteRecord.task.deletedAt == null`)
- `REMOTE_DELETED` (`localTask.deletedAt == null && remoteRecord.task.deletedAt != null`)
- `LOCAL_DELETED` (`localTask.deletedAt != null && remoteRecord.task.deletedAt == null`)
- `BOTH_DELETED` (`localTask.deletedAt != null && remoteRecord.task.deletedAt != null`)

### `ConflictDiff`
- `posture: ConflictDeletionPosture`
- `differingFields: Set<ConflictField>`
- `hasFieldDifferences: Boolean`

### `ConflictInspection`
- `snapshot: ConflictSnapshot`
- `diff: ConflictDiff`

### `ConflictResolutionChoice` (`sealed interface`)
- `data object KeepLocal : ConflictResolutionChoice`
- `data object AcceptRemote : ConflictResolutionChoice`
- `data class ManualResolve(val draft: TaskDraft) : ConflictResolutionChoice`
- `data object AcceptDeletion : ConflictResolutionChoice`
- `data class SaveAsNewTask(val draft: TaskDraft) : ConflictResolutionChoice`
- `data object KeepLocalDeletion : ConflictResolutionChoice`

### `ConflictResolutionResult`
- `val resolvedTaskId: String`
- `val createdNewTaskId: String? = null`
- `val queuedForSync: Boolean`

### `ConflictResolutionError` (`sealed interface`)
- `data object ConflictNotFound : ConflictResolutionError`
- `data object Unauthenticated : ConflictResolutionError`
- `data object SessionExpired : ConflictResolutionError`
- `data object OwnershipMismatch : ConflictResolutionError`
- `data class InvalidChoiceForPosture(val posture: ConflictDeletionPosture) : ConflictResolutionError`
- `data class Validation(val error: TaskError.Validation) : ConflictResolutionError`
- `data object StorageFailure : ConflictResolutionError`

---

## 2. Domain Contracts (`feature/sync/domain/repository/` & `usecase/`)

### `ConflictResolutionRepository`
- `fun observeConflict(ownerScope: OwnerScope, taskId: String): Flow<AppOutcome<ConflictSnapshot?, ConflictResolutionError>>`
- `suspend fun resolveConflict(ownerScope: OwnerScope, taskId: String, choice: ConflictResolutionChoice): AppOutcome<ConflictResolutionResult, ConflictResolutionError>`

### Pure-Kotlin Use Cases
- `ObserveConflictUseCase(conflictResolutionRepository, diffCalculator)` -> `Flow<AppOutcome<ConflictInspection?, ConflictResolutionError>>`
- `ResolveConflictUseCase(authRepository, taskValidator, conflictResolutionRepository, syncRepository)` -> `suspend operator fun invoke(taskId: String, choice: ConflictResolutionChoice): AppOutcome<ConflictResolutionResult, ConflictResolutionError>`
- `ResolveConflictInputUseCase(taskValidator)` or inline validation from `TaskRawInput` -> validates raw form strings (`title`, `description`, `priority`, `status`, `dueDate`) cleanly inside domain/usecase layer before `ResolveConflictUseCase`.

---

## 3. Room Local Persistence Behavior (`SyncLocalStore` / `RoomSyncLocalStore`)

No schema changes (`FieldOpsDatabase` remains `version = 2`).
Adds single-transaction `resolveConflictAtomically` in `RoomSyncLocalStore`:
- Validates active `conflict` exists for `(ownerKey, taskId)` inside `database.withTransaction`.
- Validates `choice` compatibility against `ConflictDeletionPosture`.
- Atomically applies the chosen update/tombstone/new-task-with-new-ID, clears `task_conflicts` row, clears/replaces `pending_changes` row, and returns `ConflictResolutionResult`.
