---

description: "Actionable TDD tasks for Feature 008 — Offline Synchronization Engine"
---

# Tasks: Offline Synchronization Engine

**Input**: Design documents from `specs/008-offline-sync-engine/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11. Every task MUST begin with failing Red tests tagged with `FR-xxx` / `USx`.

## Phase 1: Setup & Approved WorkManager / Hilt-Work Dependencies (`FR-002`, `AGENTS.md` §4)

**Purpose**: Add official stable WorkManager (`2.12.0`) and Hilt-Work (`1.4.0`) dependencies (once approved), configure `FieldOpsApplication` with `HiltWorkerFactory`, and add `SyncStatusScreen` / `Settings` / `Dashboard` string resources.

- [x] T001 Add `work-runtime-ktx` (`2.12.0`), `work-testing` (`2.12.0`), `hilt-work` (`1.4.0`), and KSP `hilt-compiler` (`1.4.0`) to `gradle/libs.versions.toml` and `app/build.gradle.kts`; configure `FieldOpsApplication` (`Configuration.Provider` + `HiltWorkerFactory`) and disable default `WorkManagerInitializer` in `AndroidManifest.xml` (`FR-002`)
- [x] T002 [P] Add sync status labels, best-effort background sync note, `"Sync now"` CTA, error/offline/unconfigured copy, and accessibility descriptions in `app/src/main/res/values/strings.xml` (`FR-008`, `FR-014`, `FR-015`)

---

## Phase 2: Pure-Kotlin Sync Domain Models, Contracts & Use Cases (`US1`–`US3`, `FR-001`–`FR-014`)

**Purpose**: Define pure-Kotlin sync models (`SyncStatus`, `SyncError`, `SyncStateSummary`, `ConflictSnapshot`, `SyncRunOutcome`), `SyncScheduleTrigger`, `SyncRepository`, and single-action use cases.

### Tests for Domain Layer (Red First)

- [x] T003 [P] **Red/Test** (`FR-002`, `FR-008`, `FR-014`, `US1`, `US3`): Add `FakeSyncRepository.kt` and pure-Kotlin use-case tests verifying `ObserveSyncSummaryUseCase`, `RequestForegroundSyncUseCase`, `ScheduleBackgroundSyncUseCase`, and `ObserveConflictsUseCase` in `app/src/test/kotlin/com/harid/fieldopslite/feature/sync/domain/usecase/SyncUseCasesTest.kt`

### Implementation for Domain Layer

- [x] T004 **Green/Implement** (`FR-008`, `FR-012`, `FR-014`): Create pure-Kotlin models in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/domain/model/SyncModels.kt`, `SyncScheduleTrigger.kt` in `feature/task/domain/repository/`, and `SyncRepository.kt` in `feature/sync/domain/repository/`
- [x] T005 **Green/Implement** (`FR-002`, `FR-008`, `FR-014`): Implement `ObserveSyncSummaryUseCase`, `RequestForegroundSyncUseCase`, `ScheduleBackgroundSyncUseCase`, and `ObserveConflictsUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/domain/usecase/`

---

## Phase 3: Room v1 -> v2 Migration, Conflict Persistence & Sync Engine (`US1`–`US3`, `FR-001`–`FR-014`)

**Purpose**: Add `ConflictSnapshotEntity`/`Dao`, `MIGRATION_1_2` (`FieldOpsDatabase` v2 with exported schema), single-flight `TaskSyncEngine` (shared by manual `"Sync now"` and `SyncWorker`), `WorkManagerSyncScheduler`, `OfflineSyncRepository`, and `SyncModule`.

### Tests for Database Migration, Sync Engine, Repository & Worker (Red First)

- [x] T006 [P] **Red/Test** (`FR-007`, `FR-012`, `SC-007`): Add instrumented Room `v1 -> v2` migration test `DatabaseMigrationTest` using `MigrationTestHelper` verifying existing `tasks`, `pending_changes`, and `sync_metadata` rows survive intact alongside new `task_conflicts` table and `sync_metadata` status columns in `app/src/androidTest/kotlin/com/harid/fieldopslite/core/database/DatabaseMigrationTest.kt`
- [x] T007 [P] **Red/Test** (`FR-001`–`FR-014`, `US1`–`US3`, `SC-001`–`SC-006`): Add comprehensive `TaskSyncEngineTest` verifying:
  - Offline create/update/delete push -> local revision update -> outbox acknowledgement -> `lastSuccessfulSyncAt` update,
  - **Single-flight coalescing**: concurrent `sync()` calls (e.g., manual `"Sync now"` + background trigger simultaneously) execute only 1 active run (`activeExecutions == 1`) and return the shared result cleanly,
  - Crash/interruption recovery (`IN_FLIGHT` op re-runs with same `operationId` -> idempotent `Committed` without double revision bump),
  - Partial batch failure (op 1 acked, op 2 transient failure preserved for retry),
  - Permanent local tombstones (`deletedAt != null` retained after ack, never resurrected on delta pull or `requiresFullResync` full-snapshot recovery),
  - Push `Conflict` AND overlapping pull (including remote tombstone deletion while local edit pending) persist complete local + remote `ConflictSnapshot` without overwriting unsynchronized local edits,
  - Strict owner isolation: `DeviceLocal` never syncs; mid-sync sign-out, `SessionExpired`, or account switch stops cleanly without cross-owner writes (`app/src/test/kotlin/com/harid/fieldopslite/feature/sync/data/engine/TaskSyncEngineTest.kt`)
- [x] T008 [P] **Red/Test** (`FR-008`, `FR-009`, `FR-013`, `US3`): Add `OfflineSyncRepositoryTest` verifying reactive `SyncStateSummary` states (`LOCAL_ONLY`, `SYNCED`, `PENDING`, `SYNCING`, `FAILED`, `CONFLICTED`) and `SyncErrorMapperTest` in `app/src/test/kotlin/com/harid/fieldopslite/feature/sync/data/`
- [x] T009 [P] **Red/Test** (`FR-002`, `FR-009`, `SC-002`, `SC-006`): Add instrumented `SyncWorkerTest` (`TestListenableWorkerBuilder`) verifying `Result.success()`, `Result.retry()` on transient failure, and non-retry clean exit when unauthenticated/unconfigured in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/sync/data/worker/SyncWorkerTest.kt`

### Implementation for Database Migration, Sync Engine, Worker & DI

- [x] T010 **Green/Implement** (`FR-007`, `FR-011`, `FR-012`): Implement `ConflictSnapshotEntity`, `ConflictSnapshotDao`, `ConflictSnapshotMapper`, `SyncErrorMapper`, `SyncMetadataEntity` v2 status columns, `DatabaseMigrations.MIGRATION_1_2`, update `FieldOpsDatabase` (`version = 2`), `DatabaseModule`, and `TaskDao`/`PendingChangeDao`/`SyncMetadataDao` sync helpers
- [x] T011 **Green/Implement** (`FR-003`–`FR-014`): Implement `TaskSyncEngine` (single-flight `Mutex` + active `Deferred` coalescing, crash recovery, push -> pull -> `requiresFullResync` recovery, permanent tombstones, atomic `ConflictSnapshot` persistence) and wire `SyncScheduleTrigger` in `RoomTaskRepository`
- [x] T012 **Green/Implement** (`FR-002`, `FR-008`, `FR-009`, `FR-013`, `FR-014`): Implement `SyncWorker` (`@HiltWorker`), `WorkManagerSyncScheduler` (`ExistingWorkPolicy.KEEP`, `NetworkType.CONNECTED`, exponential backoff), `OfflineSyncRepository` (reactive status + session-change auto-schedule), and `SyncModule`

---

## Phase 4: SyncStatusScreen, Settings & Dashboard Status Integration (`US3`, `FR-008`, `FR-014`, `FR-015`)

**Purpose**: Replace `SyncStatusPlaceholderScreen` with a full Material 3 `SyncStatusScreen`, surface live sync status in `SettingsScreen` and `DashboardScreen`, and wire `SyncStatusKey` in Navigation 3.

### Tests for Presentation & UI (Red First)

- [x] T013 [P] **Red/Test** (`FR-008`, `FR-014`, `US3`): Add `SyncStatusViewModelTest` covering `LocalOnly`, `Synced`, `Pending`, `Syncing` (coalesced `"Sync now"` preventing duplicate launches), `Failed`, `Conflicted`, `FirebaseNotConfigured`, and snackbar/status feedback in `app/src/test/kotlin/com/harid/fieldopslite/feature/sync/presentation/SyncStatusViewModelTest.kt`
- [x] T014 [P] **Red/Test** (`FR-008`, `FR-015`): Update `SettingsViewModelTest.kt`, `DashboardViewModelTest.kt`, and `AppNavigatorTest.kt` to verify live sync summary exposure and `SyncStatusKey` navigation
- [x] T015 [P] **Red/Test** (`FR-008`, `FR-014`, `FR-015`, `SC-008`): Create `SyncStatusScreenTest` and update `SettingsScreenTest.kt`, `DashboardScreenTest.kt`, and `PlaceholderScreensTest.kt` covering all sync states, pending/conflicted counts, last sync timestamp, best-effort notice, `"Sync now"` button, dark mode, `2.0f` font scale, and expanded layout

### Implementation for Presentation, UI & Navigation

- [x] T016 **Green/Implement** (`FR-008`, `FR-014`): Implement `SyncErrorUiMapper.kt`, `SyncStatusContract.kt`, and `SyncStatusViewModel.kt` in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/presentation/`
- [x] T017 **Green/Implement** (`FR-008`, `FR-014`, `FR-015`): Implement Cobalt-Blue M3 `SyncStatusScreen.kt` (live state badge, pending/conflicted counts, last sync time, best-effort WorkManager notice, `"Sync now"` pill CTA disabled/coalesced while syncing, loading/error/offline/unconfigured/empty states, light/dark/large-font/expanded previews)
- [x] T018 **Green/Implement** (`FR-008`, `FR-015`): Update `SettingsContract`/`SettingsViewModel`/`SettingsScreen` and `DashboardContract`/`DashboardViewModel`/`DashboardScreen` to show live sync summary; replace `SyncStatusPlaceholderKey` with `SyncStatusKey` in `NavigationKeys.kt` and `MainNavigation.kt`, and remove `SyncStatusPlaceholderScreen.kt`

---

## Phase 5: End-to-End Verification, Audits, Tracker & PR (`SC-001`–`SC-008`)

**Purpose**: Verify full app launch, Settings -> Sync Status -> `"Sync now"` -> Back navigation, Clean Architecture / Android skill audits, Gradle gates, emulator tests, and `specs/README.md` update.

- [x] T019 **Red/Green E2E** (`FR-008`, `FR-014`, `FR-015`, `SC-008`): Update `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt` for `Settings -> Sync Status -> Sync now -> Back` and live Dashboard/Settings sync badges
- [x] T020 Run `/speckit-analyze`, Clean Architecture boundary audit (pure Kotlin `domain`), `navigation-3` / `adaptive` / `edge-to-edge` / `jetpack-compose-performance` / `anr-audit-and-fix` / UI parity reviews, `android studio` / `android analyze` / `android preview`, all Gradle gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`), and `connectedDebugAndroidTest` + live emulator walkthrough
- [x] T021 Update `specs/README.md` on `feature/008-offline-sync-engine` marking Feature `007` `Done (Merged)` (`PR #9`) and Feature `008` `Done (PR Open)` ahead of single feature commit and PR targeting `main`

---

## Dependencies & Execution Order

- **Phase 1 (Approved Dependencies & App Setup)** -> **Phase 2 (Pure-Kotlin Sync Domain)** -> **Phase 3 (Room v2 Migration, Single-Flight Sync Engine & Worker)** -> **Phase 4 (`SyncStatusScreen`, Settings, Dashboard & Nav3)** -> **Phase 5 (E2E, Audits, Tracker & PR)**.
- **Strict TDD Rule**: No implementation task begins until its preceding Red test task is written and observed failing for the right reason.
