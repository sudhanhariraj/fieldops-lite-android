# Research: Feature 008 — Offline Synchronization Engine

## Decision 1: Official WorkManager & Hilt-Work Versions (`AGENTS.md` §4)
- **Decision**: Use official stable `androidx.work:work-runtime-ktx:2.12.0` + `androidx.work:work-testing:2.12.0` (verified from [AndroidX Work release notes](https://developer.android.com/jetpack/androidx/releases/work)) and `androidx.hilt:hilt-work:1.4.0` + `androidx.hilt:hilt-compiler:1.4.0` via KSP (verified from [AndroidX Hilt release notes](https://developer.android.com/jetpack/androidx/releases/hilt), matching existing `androidxHilt = "1.4.0"`).
- **Application & Manifest Wiring**: Configure `FieldOpsApplication` to implement `Configuration.Provider` using injected `HiltWorkerFactory`, and disable WorkManager's default `WorkManagerInitializer` provider in `AndroidManifest.xml` so `HiltWorkerFactory` is always used cleanly for `@HiltWorker SyncWorker`.

## Decision 2: Single-Flight Sync Coordination (Manual "Sync now" + WorkManager)
- **Decision**: Implement `@Singleton class TaskSyncEngine` owning a `Mutex`-protected active `CompletableDeferred<AppOutcome<SyncRunOutcome, SyncError>>` keyed by `ownerId`.
  - Whether invoked from `SyncWorker` (background) or `RequestForegroundSyncUseCase` (manual `"Sync now"`), callers enter `TaskSyncEngine.sync(ownerId)`:
    - If a run for `ownerId` is already active, the second caller **awaits the exact same in-flight `Deferred`** instead of launching a second push/pull loop.
    - If an old run for a *different* `ownerId` is winding down after account switch/sign-out, `TaskSyncEngine` checks `authRepository.currentSession()` at every operation boundary (`FR-013`) so the stale run exits cleanly, and the new owner waits on a `syncLock` mutex before starting.
  - `WorkManagerSyncScheduler` uses `ExistingWorkPolicy.KEEP` with unique work name `"fieldops_sync_${ownerKey}"`, `NetworkType.CONNECTED`, and exponential backoff (`30s` initial).
- **Rationale**: Prevents duplicate network calls, prevents interleaved push/pull races between manual `"Sync now"` taps and WorkManager workers, and guarantees zero duplicate remote writes.

## Decision 3: Push-Then-Pull Engine With Interruption, Partial Failure & Full-Snapshot Recovery
- **Decision**:
  1. **Startup / Crash Recovery**: Any `IN_FLIGHT` outbox rows left from an interrupted process crash are treated as eligible for push (`sequenceNumber ASC`) using their existing `operationId` (leveraging Feature `007`'s idempotent `lastOperationId` check).
  2. **Push Loop**: Processes pending changes sequentially by `sequenceNumber ASC`. Skip if a `ConflictSnapshot` already exists for `(ownerKey, taskId)`. Re-checks active `AuthSession` before each item.
     - `Committed(remoteRecord)` -> inside one Room transaction: delete `PendingChange` by `operationId`, and update local `TaskEntity.revision = remoteRecord.task.revision` (only updating fields if no newer `PENDING` row exists for that `taskId`!).
     - `Conflict(remoteRecord)` -> inside one Room transaction: capture complete local `TaskEntity` + `remoteRecord` into `task_conflicts`, delete that conflicting `PendingChange` by `operationId` so it doesn't loop forever, keeping local task data untouched.
     - Transient error (`NetworkUnavailable`, `Unavailable`, `RateLimited`) -> increment `attemptCount`, set `syncStatus = FAILED`, record `SyncError`, and signal retry (`Result.retry()`).
     - Auth error (`Unauthenticated`, `SessionExpired`) -> leave outbox `PENDING`, stop sync, surface `SyncError.Unauthenticated` / `SessionExpired`.
  3. **Pull Loop**: Paginates `taskRemoteRepository.fetchChanges(ownerId, cursor, pageSize)`.
     - If `requiresFullResync == true`, invokes paginated `fetchAllTasks(ownerId)` and reconciles in Room: previously synced active tasks (`revision >= 1L`, no pending outbox, no conflict) absent from remote snapshot are tombstoned (`deletedAt = now`); local pending tasks missing/changed remotely create `ConflictSnapshot` rather than overwriting local edits.
     - For each pulled `RemoteTaskRecord`, inside a Room transaction:
       - If task has no `PendingChange` and no `ConflictSnapshot`, insert/update local `TaskEntity` (persisting remote tombstones permanently!).
       - If task HAS an active `PendingChange` (with `remoteRecord.lastOperationId != pending.operationId`), NEVER overwrite local `TaskEntity`; instead persist `ConflictSnapshot` (preserving both complete local `Task` and remote `RemoteTaskRecord` including tombstone state!) and clear the conflicting `PendingChange` atomically.
     - Persist updated `remoteCursor` after each committed page so interruptions never re-pull committed pages indefinitely.
  4. **Final Metadata Update**: Persist `lastSuccessfulSyncAt`, `lastSyncStatus`, and `lastSyncError` in `sync_metadata`.

## Decision 4: Room Schema `v1 -> v2` Migration & Permanent Local Tombstones
- **Decision**: Bump `FieldOpsDatabase` from `version = 1` to `version = 2` (`exportSchema = true`), adding:
  - `task_conflicts` table (`ConflictSnapshotEntity`) with unique index on `(owner_key, task_id)`.
  - `last_sync_status` (`TEXT NOT NULL DEFAULT 'IDLE'`) and `last_sync_error` (`TEXT`) columns on `sync_metadata`.
  - Explicit `MIGRATION_1_2` in `core/database/DatabaseMigrations.kt` + instrumented `MigrationTestHelper` test (`DatabaseMigrationTest.kt`) verifying existing `v1` rows survive intact.
- **Tombstones**: Local `TaskEntity` rows with `deleted_at_epoch_ms != null` are retained permanently (`FR-011`) and never auto-purged.
