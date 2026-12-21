# Research Notes: Feature 009 — Conflict Resolution and Reliability

## Decisions & Codebase Verification

1. **Reuse Feature 008 `task_conflicts` Schema (Room v2 — No Schema Bump Needed)**
   - **Verified**: `FieldOpsDatabase` v2 (`app/schemas/.../2.json`) already stores complete local and remote task snapshots in `task_conflicts` (`ConflictSnapshotEntity`) with unique `(owner_key, task_id)` indexing, `ConflictSnapshotDao` (`observeByOwner`, `getByOwnerAndTask`, `upsert`, `deleteByOwnerAndTask`), and `sync_metadata` status columns (`last_sync_status`, `last_sync_error`).
   - **Decision**: Add `observeByOwnerAndTask` query to `ConflictSnapshotDao` without changing table columns or bumping Room schema version.

2. **Atomic Conflict Resolution Anchoring (`remoteRecord.task.revision`)**
   - **Verified**: `FirestoreTaskRemoteDataSource.updateTask` / `deleteTask` compare `existing.task.revision == request.expectedRevision` inside a Firestore transaction and return `RemoteMutationOutcome.Conflict(existing)` on mismatch. `RemoteTaskDtoMapper.toUpdatePayload` intentionally leaves `deletedAt` untouched and increments revision.
   - **Decision**:
     - `KeepLocal` and `ManualResolve` (when `remoteDeletedAt == null`) atomically update `tasks` with `revision = remoteRecord.task.revision`, delete `task_conflicts` + any old outbox row for `(ownerKey, taskId)`, and insert a `PENDING` `PendingChangeEntity` (`UPDATE`, `baseRevision = remoteRecord.task.revision`, fresh `operationId`, `attemptCount = 0`).
     - `AcceptRemote` and `AcceptDeletion` atomically write `remoteRecord.task` (including `revision` and `deletedAt`) to `tasks`, clear `task_conflicts` and stale `pending_changes`, and require zero push.
     - `SaveAsNewTask` (when `remoteDeletedAt != null`) keeps the original `(ownerKey, taskId)` permanently tombstoned using `remoteRecord.task`, clears the conflict + stale outbox entry for the original `taskId`, generates a brand-new `newTaskId = idGenerator.newId()`, inserts a fresh `TaskEntity` (`createdAt = now`, `updatedAt = now`, `deletedAt = null`, `revision = 0L`), and inserts a fresh `CREATE` `PendingChangeEntity` for `newTaskId` with `baseRevision = 0L` and `newOperationId`.
     - `KeepLocalDeletion` (when `localDeletedAt != null && remoteDeletedAt == null`) keeps the local tombstone in `tasks`, clears `task_conflicts`, and enqueues a `DELETE` `PendingChangeEntity` anchored to `baseRevision = remoteRecord.task.revision`.

3. **Outbox Coalescing Across `FAILED` Updates & Deletions (`FR-007`)**
   - **Verified**: Previously, `RoomTaskLocalDataSource.updateTaskAtomically` / `deleteTaskAtomically` queried `pendingChangeDao.findByTaskAndStatus(ownerKey, taskId, PendingChangeStatus.PENDING.name)`. When a task mutation failed remotely (`sync_status = FAILED`), a subsequent edit or delete created a second pending operation instead of superseding the `FAILED` one.
   - **Decision**: Query `pendingChangeDao.findAnyForTask(ownerKey, taskId)` and extend `OutboxReconciler` so non-`IN_FLIGHT` `FAILED` ops supersede cleanly into a single `PENDING` row with `attemptCount = 0` and fresh `operationId`, and `deleteTaskAtomically` clears any matching conflict row safely per deletion policy.

4. **Navigation 3 & Assisted Hilt ViewModel**
   - **Verified**: `NavigationKeys.kt` + `MainNavigation.kt` use `@Serializable` `NavKey` and `@HiltViewModel(assistedFactory = ...)` (as in `TaskDetailKey` / `TaskFormKey`).
   - **Decision**: Add `@Serializable data class ConflictResolutionKey(val taskId: String) : NavKey` reachable from both `SyncStatusKey` and `TaskDetailKey`.
