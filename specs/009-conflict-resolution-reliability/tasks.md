---

description: "Actionable TDD tasks for Feature 009 — Conflict Resolution and Reliability"
---

# Tasks: Conflict Resolution and Reliability

**Input**: Design documents from `specs/009-conflict-resolution-reliability/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11. Every task MUST begin with failing Red tests tagged with `FR-xxx` / `USx`.

## Phase 1: String Resources (`FR-001`, `FR-002`, `FR-006`, `FR-010`)

- [x] T001 Add conflict inspection, field-diff badges, local/remote comparison labels, action CTAs (`Keep local`, `Accept remote`, `Manual resolve`, `Accept deletion`, `Save as new task`, `Keep local deletion`), offline/validation messages, and Task Detail / Sync Status conflict banner copy in `app/src/main/res/values/strings.xml` (`FR-001`, `FR-002`, `FR-006`, `FR-010`)

---

## Phase 2: Pure-Kotlin Conflict Comparison & Resolution Domain (`US1`–`US4`, `FR-001`–`FR-005`, `FR-008`)

### Tests for Domain Layer (Red First)

- [x] T002 [P] **Red/Test** (`FR-001`, `US1`): Add pure-Kotlin `ConflictDiffCalculatorTest.kt` verifying differing-field detection across `title`, `description`, `priority`, `status`, `dueDate`, and `deletionState` (`ACTIVE_BOTH`, `REMOTE_DELETED`, `LOCAL_DELETED`, `BOTH_DELETED`), with zero auto-merge of non-overlapping edits
- [x] T003 [P] **Red/Test** (`FR-002`–`FR-005`, `FR-008`, `US2`, `US3`): Add `FakeConflictResolutionRepository.kt` and `ConflictResolutionUseCasesTest.kt` verifying `ObserveConflictUseCase` and `ResolveConflictUseCase` (draft validation, active account check, ownership mismatch guard, background sync scheduling on queued choices vs. no-push on `AcceptRemote`/`AcceptDeletion`)

### Implementation for Domain Layer

- [x] T004 **Green/Implement** (`FR-001`, `FR-002`): Implement `ConflictResolutionModels.kt` and `ConflictDiffCalculator.kt` in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/domain/`
- [x] T005 **Green/Implement** (`FR-002`–`FR-005`, `FR-008`): Implement `ConflictResolutionRepository.kt`, `ObserveConflictUseCase.kt`, and `ResolveConflictUseCase.kt` in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/domain/`

---

## Phase 3: Atomic Resolution Transactions & Lifecycle Hardening (`FR-003`–`FR-008`, `SC-002`–`SC-005`)

### Tests for Data, Sync Engine Re-Conflict & Outbox Hardening (Red First)

- [x] T006 [P] **Red/Test** (`FR-007`, `US3`): Extend `OutboxReconcilerTest.kt` and `RoomTaskLocalDataSourceTest.kt` verifying `FAILED` `UPDATE`/`CREATE` coalesces cleanly on subsequent edit/delete (`PENDING` reset, `attemptCount = 0`, no duplicate rows) and delete-while-conflicted safety
- [x] T007 [P] **Red/Test** (`FR-003`, `FR-004`, `SC-002`, `SC-004`): Add `OfflineConflictResolutionRepositoryTest.kt` and instrumented `RoomSyncLocalStoreConflictTest.kt` verifying:
  - `KeepLocal` & `ManualResolve`: atomic Room update (`revision = remoteRecord.task.revision`), conflict cleared, `UPDATE` queued offline (`baseRevision = remoteRecord.task.revision`)
  - `AcceptRemote` & `AcceptDeletion`: remote snapshot/tombstone applied, conflict + stale outbox cleared, no push queued
  - `SaveAsNewTask`: original ID stays permanently tombstoned (`deletedAt != null`), genuinely new task ID + reset timestamps (`revision = 0`) + fresh `CREATE` outbox queued
  - `KeepLocalDeletion`: local tombstone kept, `DELETE` anchored to `remoteRecord.task.revision`
  - Strict `OwnerScope.Account` rejection on wrong/signed-out owner
- [x] T008 [P] **Red/Test** (`FR-003`, `FR-007`, `SC-003`, `US3`): Extend `TaskSyncEngineTest.kt` verifying re-conflict when remote advances (`revision > remoteRecord.task.revision`) after saving `KeepLocal`/`ManualResolve` (no silent overwrite) and delete-beats-failed-update end-to-end

### Implementation for Data & Lifecycle Hardening

- [x] T009 **Green/Implement** (`FR-007`): Harden `OutboxReconciler.kt` and `RoomTaskLocalDataSource.kt` (`findAnyForTask` coalescing across `FAILED` entries and conflict cleanup on explicit delete)
- [x] T010 **Green/Implement** (`FR-003`–`FR-005`, `FR-008`): Update `ConflictSnapshotDao.kt`, `SyncLocalStore.kt`, `RoomSyncLocalStore.kt`, implement `OfflineConflictResolutionRepository.kt`, and bind `ConflictResolutionRepository` in `SyncModule.kt`

---

## Phase 4: Conflict Resolution UI, SyncStatus / TaskDetail Integration & Navigation 3 (`FR-001`–`FR-010`, `SC-001`–`SC-005`)

### Tests for ViewModels, Navigator & Compose UI (Red First)

- [x] T011 [P] **Red/Test** (`FR-001`–`FR-005`, `US1`–`US4`): Add `ConflictResolutionViewModelTest.kt` and update `SyncStatusViewModelTest.kt`, `TaskDetailViewModelTest.kt`, and `AppNavigatorTest.kt` verifying conflict inspection, all resolution actions, validation errors, Back without resolving, conflicted tasks list in Sync Status, conflict banner + navigation in Task Detail, and `ConflictResolutionKey` navigation
- [x] T012 [P] **Red/Test** (`FR-001`, `FR-002`, `FR-006`, `FR-010`, `SC-001`, `SC-005`): Add `ConflictResolutionScreenTest.kt` and update `SyncStatusScreenTest.kt` and `TaskDetailScreenTest.kt` covering field-diff comparison, remote-deletion choices, manual editing + due date picker, dark mode, `2.0f` font scale, and expanded layout

### Implementation for Presentation, UI & Navigation

- [x] T013 **Green/Implement** (`FR-001`–`FR-005`, `FR-010`): Implement `ConflictResolutionContract.kt` and `@HiltViewModel(assistedFactory = ...)` `ConflictResolutionViewModel.kt` in `app/src/main/kotlin/com/harid/fieldopslite/feature/sync/presentation/conflict/`
- [x] T014 **Green/Implement** (`FR-001`–`FR-005`, `FR-010`): Implement Cobalt-Blue M3 `ConflictResolutionScreen.kt` (side-by-side / comparison cards for all 5 fields + deletion state, diff badges, revision/timestamp chips, offline indicator, explicit posture actions + validated 5-field manual editor, Loading/NotFound/Error states, Light/Dark/Large-Font/Expanded previews)
- [x] T015 **Green/Implement** (`FR-006`, `FR-010`): Update `SyncStatusContract`/`SyncStatusViewModel`/`SyncStatusScreen` (conflicted tasks list with tap-to-resolve), `TaskDetailContract`/`TaskDetailViewModel`/`TaskDetailScreen` (conflict banner + resolve CTA + safe guard on silent status/edit while conflicted), `NavigationKeys.kt` (`ConflictResolutionKey`), and `MainNavigation.kt`

---

## Phase 5: End-to-End Verification, Audits, Tracker & PR (`SC-001`–`SC-005`)

- [x] T016 **Red/Green E2E** (`FR-006`, `FR-010`, `SC-005`): Update `MainNavigationTest.kt` (plus `PlaceholderScreensTest.kt` if needed) verifying `SyncStatus -> ConflictResolution -> Back` and `TaskDetail -> ConflictResolution` navigation
- [x] T017 Run `/speckit-analyze`, Clean Architecture boundary audit (pure Kotlin `domain`), `navigation-3` / `adaptive` / `edge-to-edge` / `jetpack-compose-performance` / `anr-audit-and-fix` / UI parity reviews, `android studio analyze-file` / `android analyze` / `android preview render`, all Gradle gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`), and `connectedDebugAndroidTest` + live emulator walkthrough
- [x] T018 Update `specs/README.md` on `feature/009-conflict-resolution-reliability` marking Feature `008` `Done (Merged)` (`PR #10`) and Feature `009` `Done (PR Open)` ahead of single feature commit and PR targeting `main`
