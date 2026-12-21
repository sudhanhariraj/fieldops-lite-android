# Implementation Plan: Offline Synchronization Engine

**Branch**: `feature/008-offline-sync-engine` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/008-offline-sync-engine/spec.md](spec.md)

## Summary

Implement the owner-scoped offline synchronization engine (`TaskSyncEngine` with single-flight `Mutex` + `Deferred` coalescing, push-then-pull transactional Room synchronization, `operationId` crash recovery, permanent local tombstones, `task_conflicts` snapshot persistence via Room `v1 -> v2` migration, WorkManager background scheduling via `@HiltWorker SyncWorker`, and `SyncStatusScreen` + live `Settings`/`Dashboard` status integration) while keeping Room authoritative for all UI reads and cleanly separating Feature `009`'s conflict-resolution UI.

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**:
- Existing stack: Compose M3 (`2026.03.01`), Navigation 3 (`1.2.2`), Hilt (`2.61` KSP), Room (`2.8.5`), Coroutines/Flow (`1.11.0`), Firebase Auth & Firestore (`BoM 35.3.0`)
- **New dependencies (require explicit approval per `AGENTS.md` §4)**:
  - `androidx.work:work-runtime-ktx:2.12.0` (WorkManager background constraints + exponential backoff)
  - `androidx.work:work-testing:2.12.0` (instrumented `WorkManager` / `TestListenableWorkerBuilder` verification)
  - `androidx.hilt:hilt-work:1.4.0` + `androidx.hilt:hilt-compiler:1.4.0` via KSP (`@HiltWorker` `SyncWorker` injection)
**Storage**: Room `FieldOpsDatabase` bumped `version = 1 -> 2` (`exportSchema = true`, explicit `MIGRATION_1_2` adding `task_conflicts` and `sync_metadata` status columns, tested with `MigrationTestHelper`)
**Testing**: JUnit 5 + `kotlinx-coroutines-test` + Turbine (unit/engine/ViewModel/conflict/idempotency tests with fakes/in-memory stores), JUnit 4 + `MigrationTestHelper` + `TestListenableWorkerBuilder` + `createAndroidComposeRule` (instrumented Room migration, worker, UI, and Navigation 3 tests)
**Target Platform**: Android (`minSdk 28`, `compileSdk 37`, `targetSdk 37`)
**Project Type**: Single `:app` Android module packaged by feature
**Constraints**: Pure Kotlin `domain` (zero WorkManager/Room/Firebase/Android imports), ViewModels call use cases only, single-flight sync lock coalescing manual `"Sync now"` and `SyncWorker`, permanent local tombstones, zero silent merges or overwriting unsynchronized edits, `>= 48dp` touch targets, light/dark/large-font/expanded previews, `spotlessCheck` + `lintDebug` + `connectedDebugAndroidTest` clean

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Complies fully — WorkManager + Hilt-Work via KSP, Room schema export + migration test, Navigation 3, MVVM + Clean Architecture, Cobalt-Blue M3 UI parity.
- **II. Test-First (NON-NEGOTIABLE)**: Enforced — Red failing tests written before every engine, DAO/migration, worker, repository, ViewModel, and Compose screen task, tagged with `FR-xxx` / `USx`.
- **III. Clean Architecture Boundaries**: `feature/sync/domain/` is pure Kotlin. `WorkManager`, `HiltWorker`, Room DAOs, and `TaskLocalDataSource` stay strictly inside `data` / `worker` / `di`. `feature/task` triggers scheduling only through a pure-Kotlin `SyncScheduleTrigger` interface.
- **IV. Spec-Driven Scope**: Strictly implements `FR-001`–`FR-015`. Excludes Conflict Resolution UI, per-field diffs, and user resolution actions (`009`).
- **V. Verified Dependencies**: `androidx.work` `2.12.0` and `androidx.hilt:hilt-work` / `hilt-compiler` `1.4.0` verified from official AndroidX release pages (`2026`); flagged for explicit user approval before editing Gradle files.
- **VI. Complete Features**: `SyncStatusScreen` covers Loading, Local-only, Synced, Pending, Syncing, Failed, Conflicted, Unconfigured, and Offline states with light/dark/large-font/expanded previews.
- **VII. Simplicity**: Single `TaskSyncEngine` shared by both foreground `"Sync now"` and `SyncWorker`, reusing Feature `002`'s outbox & Feature `007`'s `TaskRemoteRepository`.

## Project Structure

```text
specs/008-offline-sync-engine/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── checklists/
│   └── requirements.md
└── tasks.md
```

### Source Code & Tests (`:app`)

- **Dependencies & App/Manifest Setup**:
  - `gradle/libs.versions.toml`, `app/build.gradle.kts` (`work-runtime-ktx`, `work-testing`, `hilt-work`, `hilt-compiler`)
  - `FieldOpsApplication.kt` (`Configuration.Provider` with `HiltWorkerFactory`) + `AndroidManifest.xml` (disable default `WorkManagerInitializer`)
- **Database Schema v2 & Local Support (`core/database/` + `feature/task/data/local/`)**:
  - `core/database/DatabaseMigrations.kt` (`MIGRATION_1_2`) + `DatabaseModule.kt` (`addMigrations(MIGRATION_1_2)` + `ConflictSnapshotDao`)
  - `FieldOpsDatabase.kt` (`version = 2`, `exportSchema = true`) + exported `app/schemas/.../2.json`
  - `feature/task/domain/repository/SyncScheduleTrigger.kt` (no-op default or bound in `SyncModule`) + `RoomTaskRepository` hook on `OwnerScope.Account` mutations
  - `feature/task/data/local/dao/{TaskDao, PendingChangeDao, SyncMetadataDao}` (add sync-engine atomic query/update methods needed for push ack, pull upsert, status/error persistence, and full-resync tombstone reconciliation)
- **Sync Domain (`app/src/main/kotlin/com/harid/fieldopslite/feature/sync/domain/`)**:
  - `model/SyncModels.kt` (`SyncStatus`, `SyncError`, `SyncStateSummary`, `ConflictSnapshot`, `SyncRunOutcome`)
  - `repository/SyncRepository.kt`
  - `usecase/{ObserveSyncSummaryUseCase, RequestForegroundSyncUseCase, ScheduleBackgroundSyncUseCase, ObserveConflictsUseCase}.kt`
- **Sync Data, Engine, Worker & DI (`app/src/main/kotlin/com/harid/fieldopslite/feature/sync/data/`, `di/`)**:
  - `local/entity/ConflictSnapshotEntity.kt`, `local/dao/ConflictSnapshotDao.kt`, `mapper/{ConflictSnapshotMapper, SyncErrorMapper}.kt`
  - `engine/TaskSyncEngine.kt` (single-flight `Mutex` + active `Deferred` coalescing, push -> pull -> full-snapshot recovery -> permanent tombstones -> `ConflictSnapshot` persistence)
  - `worker/SyncWorker.kt` (`@HiltWorker` `CoroutineWorker`)
  - `scheduler/WorkManagerSyncScheduler.kt` (`ExistingWorkPolicy.KEEP`, `NetworkType.CONNECTED`, exponential backoff; implements `SyncScheduleTrigger`)
  - `repository/OfflineSyncRepository.kt` (reactive `SyncStateSummary` + `syncNow()` + auth/session change observer triggering background sync)
  - `di/SyncModule.kt`
- **Sync Presentation, Settings, Dashboard & Navigation**:
  - `feature/sync/presentation/{SyncStatusContract, SyncStatusViewModel, SyncStatusScreen}.kt` (Cobalt-Blue M3 design replacing `SyncStatusPlaceholderScreen.kt`)
  - Update `SettingsContract.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt` (live `SyncStatusUi` in Settings)
  - Update `DashboardContract.kt`, `DashboardViewModel.kt`, `DashboardScreen.kt` (live sync status chip in Dashboard)
  - Update `NavigationKeys.kt` (`SyncStatusKey` replacing `SyncStatusPlaceholderKey`) & `MainNavigation.kt` (remove `SyncStatusPlaceholderScreen.kt`)
  - Update `app/src/main/res/values/strings.xml`
- **Tests (`app/src/test/` & `app/src/androidTest/`)**:
  - Unit: `TaskSyncEngineTest` (offline/online, single-flight concurrent `syncNow` + worker coalescing, crash recovery idempotency, partial batch failure, permanent tombstones, full-snapshot recovery, push conflict, overlapping pull + remote tombstone conflict, account switch/sign-out/expired interruption), `OfflineSyncRepositoryTest`, `SyncUseCasesTest`, `SyncStatusViewModelTest`, updated `SettingsViewModelTest`, `DashboardViewModelTest`, `AppNavigatorTest`
  - Instrumented: `DatabaseMigrationTest` (`v1 -> v2`), `SyncWorkerTest` (`TestListenableWorkerBuilder`), `SyncStatusScreenTest`, updated `SettingsScreenTest`, `DashboardScreenTest`, `PlaceholderScreensTest`, `MainNavigationTest`

## Complexity Tracking

No Constitution or `AGENTS.md` exceptions required. Adding `androidx.work` (`2.12.0`) and `androidx.hilt:hilt-work` / `hilt-compiler` (`1.4.0`) requires explicit user approval per `AGENTS.md` §4 before editing Gradle files.
