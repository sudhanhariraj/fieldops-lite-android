# Quickstart Validation Guide: Feature 008 — Offline Synchronization Engine

## 1. Local Build, Unit Tests, Lint & Format Gates

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
```

## 2. Specific Verification Scenarios Required Before Sign-Off

1. **Offline Mutation -> Pending Count -> Online Sync -> Synced**:
   - Create/edit/delete tasks offline under an authenticated account -> verify local tasks update immediately, pending outbox entries accrue (`SyncStatus.PENDING`), and `SyncStatusScreen` / `Settings` / `Dashboard` display pending count.
   - Restore connectivity and run sync (both via `TaskSyncEngine` / `SyncWorker` and `"Sync now"`) -> verify outbox drains, local revisions advance, `lastSuccessfulSyncAt` updates, and `SyncStatus` becomes `SYNCED`.
2. **Single-Flight Coordination (`Sync now` + WorkManager)**:
   - Launch concurrent `syncNow()` calls and overlapping `SyncWorker` execution for the same owner -> verify only **one** active sync run executes (`activeExecutions == 1`) and concurrent callers await the single shared result without duplicate network writes.
3. **Interruption, Partial Failure & Idempotency**:
   - Simulate process failure after remote `create`/`update`/`delete` succeeds (`operationId`) before local ack, and partial batch failure where op 1 succeeds and op 2 hits `Unavailable` -> verify retry acknowledges op 1 idempotently without incrementing revision twice and retries op 2 cleanly.
4. **Permanent Local Tombstones & Conflict Preservation**:
   - Verify synced deleted tasks stay permanently in SQLite (`deletedAt != null`), are excluded from active queries, and never resurrect across incremental pulls or `requiresFullResync` full-snapshot recovery.
   - Verify push conflict and overlapping pull conflict (including remote tombstone deletions) persist complete local + remote snapshots in `task_conflicts` without overwriting pending local edits.
5. **Room `v1 -> v2` Migration & Instrumented UI / WorkManager Tests**:
   - Run `.\gradlew.bat connectedDebugAndroidTest` verifying `DatabaseMigrationTest` (`v1 -> v2`), `SyncWorkerTest` (`TestListenableWorkerBuilder`), `SyncStatusScreenTest` (Light/Dark/`2.0f`/Expanded across all states), `SettingsScreenTest`, `DashboardScreenTest`, and `MainNavigationTest` (`Settings -> Sync Status -> Sync now -> Back`).
