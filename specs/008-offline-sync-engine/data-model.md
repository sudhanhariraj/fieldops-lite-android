# Data Model & Contracts: Feature 008 — Offline Synchronization Engine

> Extends `FieldOpsDatabase` from `v1` to `v2` with explicit `MIGRATION_1_2` and exported schema (`app/schemas/com.harid.fieldopslite.core.database.FieldOpsDatabase/2.json`).

---

## 1. Domain Models (`feature/sync/domain/model/`, Pure Kotlin)

### `SyncStatus` (`enum`)
- `LOCAL_ONLY` (unauthenticated / `OwnerScope.DeviceLocal`)
- `SYNCED` (authenticated, `pendingCount == 0`, `conflictedCount == 0`, no active failure)
- `PENDING` (authenticated, `pendingCount > 0`, idle waiting for sync/connectivity)
- `SYNCING` (sync currently running via WorkManager or manual `"Sync now"`)
- `FAILED` (last sync attempt failed with `lastError` and pending/pull work remains)
- `CONFLICTED` (`conflictedCount > 0`, takes precedence or surfaces alongside pending count so user is aware conflicts need Feature `009` attention)

### `SyncError` (`sealed interface`)
- `data object FirebaseNotConfigured : SyncError`
- `data object Unauthenticated : SyncError`
- `data object SessionExpired : SyncError`
- `data object NetworkUnavailable : SyncError`
- `data object ServiceUnavailable : SyncError`
- `data object RateLimited : SyncError`
- `data object PermissionDenied : SyncError`
- `data object InvalidRemoteData : SyncError`
- `data object StorageFailure : SyncError`
- `data object Unknown : SyncError`

### `SyncStateSummary`
- `ownerScope: OwnerScope`
- `status: SyncStatus`
- `pendingCount: Int`
- `conflictedCount: Int`
- `lastSuccessfulSyncAt: Instant?`
- `lastError: SyncError?`
- `isSyncInProgress: Boolean`
- `isFirebaseConfigured: Boolean`

### `ConflictSnapshot`
Durable conflict record preserving complete local and remote versions (`FR-012`):
- `conflictId: String` (PK, UUID or `"$ownerKey:$taskId"`)
- `ownerScope: OwnerScope.Account`
- `taskId: String`
- `localTask: Task` (complete local task snapshot including `deletedAt` and `revision`)
- `remoteRecord: RemoteTaskRecord` (complete remote snapshot including `task.deletedAt`, `task.revision`, `serverUpdatedAt`, `lastOperationId`)
- `detectedAt: Instant`

### `SyncRunOutcome` (`sealed interface`)
- `data class Succeeded(val pushedCount: Int, val pulledCount: Int, val conflictCount: Int) : SyncRunOutcome`
- `data class PartialFailure(val pushedCount: Int, val pulledCount: Int, val conflictCount: Int, val error: SyncError) : SyncRunOutcome`
- `data object NothingToSync : SyncRunOutcome`
- `data object StoppedByAccountChange : SyncRunOutcome`

---

## 2. Domain Contracts (`feature/sync/domain/repository/` & `core/common/`)

### `SyncScheduleTrigger` (`feature/task/domain/repository/SyncScheduleTrigger.kt` or `core/common/`)
Pure-Kotlin interface called by `RoomTaskRepository` after `OwnerScope.Account` mutations (`create`, `update`, `delete`) so `feature/task` stays decoupled from `WorkManager`:
- `fun scheduleSyncForAccount(ownerScope: OwnerScope.Account)`

### `SyncRepository` (`feature/sync/domain/repository/SyncRepository.kt`)
- `fun observeSyncSummary(): Flow<SyncStateSummary>`
- `fun observeConflicts(ownerScope: OwnerScope): Flow<AppOutcome<List<ConflictSnapshot>, SyncError>>`
- `suspend fun syncNow(): AppOutcome<SyncRunOutcome, SyncError>`
- `fun scheduleBackgroundSyncIfNeeded()`

---

## 3. Room Schema Additions (`v1 -> v2`)

### Table `task_conflicts` (`ConflictSnapshotEntity`)
- `conflict_id TEXT NOT NULL PRIMARY KEY`
- `owner_key TEXT NOT NULL`
- `task_id TEXT NOT NULL`
- `detected_at_epoch_ms INTEGER NOT NULL`
- Local fields: `local_title TEXT NOT NULL`, `local_description TEXT NOT NULL`, `local_priority TEXT NOT NULL`, `local_status TEXT NOT NULL`, `local_due_date TEXT`, `local_created_at_epoch_ms INTEGER NOT NULL`, `local_updated_at_epoch_ms INTEGER NOT NULL`, `local_deleted_at_epoch_ms INTEGER`, `local_revision INTEGER NOT NULL`
- Remote fields: `remote_title TEXT NOT NULL`, `remote_description TEXT NOT NULL`, `remote_priority TEXT NOT NULL`, `remote_status TEXT NOT NULL`, `remote_due_date TEXT`, `remote_created_at_epoch_ms INTEGER NOT NULL`, `remote_updated_at_epoch_ms INTEGER NOT NULL`, `remote_deleted_at_epoch_ms INTEGER`, `remote_revision INTEGER NOT NULL`, `remote_server_updated_at_epoch_ms INTEGER NOT NULL`, `remote_last_operation_id TEXT NOT NULL`
- Unique index: `index_task_conflicts_owner_key_task_id` on `("owner_key", "task_id")`

### Updated Table `sync_metadata` (`SyncMetadataEntity`)
- Existing columns: `owner_key`, `last_successful_sync_epoch_ms`, `remote_cursor`, `updated_at_epoch_ms`
- New columns in v2:
  - `last_sync_status TEXT NOT NULL DEFAULT 'IDLE'`
  - `last_sync_error TEXT`
