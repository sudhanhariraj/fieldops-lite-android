# Implementation Plan: Conflict Resolution and Reliability

**Branch**: `feature/009-conflict-resolution-reliability` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/009-conflict-resolution-reliability/spec.md](spec.md)

## Summary

Implement full task-level conflict inspection and explicit offline-first resolution (`ConflictResolutionScreen`, `SyncStatusScreen` conflict list navigation, and `TaskDetailScreen` conflict banner + edit guard), while hardening outbox coalescing across `FAILED` mutations, delete-while-pending/conflicted flows, owner-switch boundaries, and permanent tombstones (`Save as new task` generates a genuinely new task ID + `CREATE` outbox operation).

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**: Existing stack only (`Compose M3 2026.03.01`, `Navigation 3 1.2.2`, `Hilt 2.61` KSP, `Room 2.8.5`, `WorkManager 2.12.0` + `hilt-work 1.4.0`, `Coroutines/Flow 1.11.0`, `Firebase BoM 35.3.0`). **Zero new dependencies required.**
**Storage**: Reuses existing Room `FieldOpsDatabase` (`version = 2`, `task_conflicts` + `pending_changes` + `tasks` + `sync_metadata`) cleanly with no schema bump; adds `observeByOwnerAndTask` query to `ConflictSnapshotDao` and single-transaction `resolveConflictAtomically` in `RoomSyncLocalStore`.
**Testing**:
- JUnit 5 + `kotlinx-coroutines-test` + Turbine: `ConflictDiffCalculatorTest`, `ConflictResolutionUseCasesTest`, `OfflineConflictResolutionRepositoryTest`, `OutboxReconcilerTest` updates, `ConflictResolutionViewModelTest`, updated `SyncStatusViewModelTest` / `TaskDetailViewModelTest` / `AppNavigatorTest`.
- JUnit 4 instrumented/Compose tests: `RoomSyncLocalStoreConflictTest`, updated `RoomTaskLocalDataSourceTest`, `ConflictResolutionScreenTest`, updated `SyncStatusScreenTest` / `TaskDetailScreenTest` / `MainNavigationTest`.
**Target Platform**: Android (`minSdk 28`, `compileSdk 37`, `targetSdk 37`)
**Constraints**: Pure Kotlin `domain` (`0` Android/Room/Compose/Firebase imports), ViewModels call use cases only, offline-first atomic Room transactions, `remoteRecord.task.revision` anchoring, never un-tombstone remote-deleted IDs, Navigation 3 assisted Hilt ViewModel (`ConflictResolutionKey`), Cobalt-Blue Material 3 design parity (`>= 48dp` touch targets, Light/Dark/Large-Font/Expanded previews), `spotlessCheck` + `lintDebug` + `connectedDebugAndroidTest` clean.

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Complies fully — Navigation 3 (`ConflictResolutionKey` + `@HiltViewModel(assistedFactory = ...)`), MVVM + Clean Architecture, KSP, zero new dependencies, M3 Cobalt-Blue parity.
- **II. Test-First (NON-NEGOTIABLE)**: Red tests written and observed failing before each domain, data, ViewModel, and UI task (`FR-001`–`FR-010`, `US1`–`US4`).
- **III. Clean Architecture Boundaries**: `ConflictDiffCalculator`, `ConflictResolutionModels`, `ConflictResolutionRepository`, `ObserveConflictUseCase`, and `ResolveConflictUseCase` live in pure Kotlin `feature/sync/domain/`.
- **IV. Spec-Driven Scope**: Strictly delivers Features `009` requirements (`FR-001`–`FR-010`); leaves auto-merge excluded.
- **V. Verified Dependencies**: Zero new Gradle dependencies added.
- **VI. Complete Features**: Covers Loading, Two-Way Active Conflict, Remote Deletion Tombstone Conflict, Local Deletion Conflict, Validation Error, NotFound/AlreadyResolved, Account Switched/Unauthenticated, offline banner, and Light/Dark/Large-Font/Expanded previews.
- **VII. Simplicity**: Reuses Feature `008` `ConflictSnapshotEntity` & `RoomSyncLocalStore` without extra DB tables or schema migrations.

## Project Structure

```text
specs/009-conflict-resolution-reliability/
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

- **Domain Layer (`feature/sync/domain/` — Pure Kotlin)**:
  - `model/ConflictResolutionModels.kt`
  - `comparison/ConflictDiffCalculator.kt`
  - `repository/ConflictResolutionRepository.kt`
  - `usecase/ObserveConflictUseCase.kt`
  - `usecase/ResolveConflictUseCase.kt`
- **Data & Lifecycle Hardening Layer (`feature/sync/data/` + `feature/task/data/` + `di/`)**:
  - Update `ConflictSnapshotDao.kt` (`observeByOwnerAndTask`)
  - Update `SyncLocalStore.kt` & `RoomSyncLocalStore.kt` (`observeConflict`, `resolveConflictAtomically`)
  - `feature/sync/data/repository/OfflineConflictResolutionRepository.kt` + bind in `SyncModule.kt`
  - Update `OutboxReconciler.kt` & `RoomTaskLocalDataSource.kt` (`findAnyForTask` coalescing across `FAILED` mutations, delete-while-conflicted safety)
- **Presentation & Navigation 3 Layer (`feature/sync/presentation/`, `feature/task/presentation/`, `navigation/`)**:
  - `feature/sync/presentation/conflict/{ConflictResolutionContract.kt, ConflictResolutionViewModel.kt, ConflictResolutionScreen.kt}`
  - Update `SyncStatusContract.kt`, `SyncStatusViewModel.kt`, `SyncStatusScreen.kt` (conflicted tasks list + tap to open conflict resolution)
  - Update `TaskDetailContract.kt`, `TaskDetailViewModel.kt`, `TaskDetailScreen.kt` (conflict warning banner + `"Resolve conflict"` CTA + guard silent edits/status toggles while conflicted)
  - Update `NavigationKeys.kt` (`ConflictResolutionKey(val taskId: String)`) & `MainNavigation.kt`
  - Update `app/src/main/res/values/strings.xml`

## Complexity Tracking

No Constitution or `AGENTS.md` exceptions required. Zero new dependencies added.
