---

description: "Actionable TDD tasks for Feature 012 — Account Deletion and Remote Data Erasure"
---

# Tasks: Account Deletion and Remote Data Erasure

**Input**: Design documents from `specs/012-account-deletion/`
**Prerequisites**: `spec.md`, `plan.md`, `data-model.md`
**Tests**: Mandatory TDD (`AGENTS.md` §11).

## Phase 1: Failing Tests Across All Layers (Red First)

- [x] T001 **Red/Test** (`FR-001`–`FR-006`, `SC-001`–`SC-003`): Add `DeleteAccountUseCaseTest` covering blank password, unauthenticated state, `FirebaseNotConfigured`, `InvalidCredentials` (aborts before sync cancel / remote / local deletion), remote erasure failure (`NetworkUnavailable` leaves local partition intact for retry), and happy-path ordered execution (`reauthenticate -> cancelAccountSync -> deleteAllUserData -> deleteCurrentUser -> clearAccountPartition`)
- [x] T002 **Red/Test** (`FR-003`, `FR-005`, `SC-001`, `SC-002`): Add data-layer and rules tests covering `OfflineSyncRepositoryTest` (`cancelAccountSync` + `clearAccountPartition`), `RoomSyncLocalStoreConflictTest` (in-memory/Room purge removes only `account_a` across `tasks`, `pending_changes`, `sync_metadata`, `task_conflicts` while preserving `device_local` and `account_b`), `FirestoreTaskRepositoryTest` (`deleteAllUserData` + unconfigured fallback), and `tests/firestore-rules/firestore.rules.test.mjs` (normal task delete still denied; owner-initiated `accountDeletionPending == true` allows owner task erasure while denying non-owner access)
- [x] T003 **Red/Test** (`FR-001`, `FR-002`, `FR-004`, `SC-003`): Update `AccountViewModelTest` and `AccountScreenTest` covering Delete Account CTA visibility (authenticated only), confirmation dialog pending-change & unresolved-conflict warning counts, password input & visibility toggle, inline validation/error states, successful deletion transition to `DeviceLocal`, and light/dark/large-font Compose previews

## Phase 2: Domain, Data, Security Rules & UI Implementation (Green)

- [x] T004 **Green/Implement** (`FR-003`–`FR-006`): Extend domain interfaces `AuthRepository` (`reauthenticateWithPassword`, `deleteCurrentUser`), `TaskRemoteRepository` (`deleteAllUserData`), `SyncScheduleTrigger` (`cancelSyncForAccount`), and `SyncRepository` (`cancelAccountSync`, `clearAccountPartition`), and implement `DeleteAccountUseCase`
- [x] T005 **Green/Implement** (`FR-003`–`FR-006`): Implement `reauthenticateWithPassword` / `deleteCurrentUser` in `FirebaseAuthRemoteDataSource` & `FirebaseAuthRepository`; implement `deleteAllUserData` in `TaskRemoteDataSource` / `FirestoreTaskRemoteDataSource` / `FirestoreTaskRepository`; update `firestore.rules` + `tests/firestore-rules/firestore.rules.test.mjs`; add `deleteAllForOwner` queries in `TaskDao`, `PendingChangeDao`, `SyncMetadataDao`, `ConflictSnapshotDao`; implement `cancelAccountSync` + atomic `clearAccountPartition` in `RoomSyncLocalStore`, `OfflineSyncRepository`, `WorkManagerSyncScheduler`, and `TaskSyncEngine`
- [x] T006 **Green/Implement** (`FR-001`, `FR-002`, `FR-004`): Add Delete Account confirmation state, events, unresolved-conflict count observation, and `DeleteAccountUseCase` execution in `AccountContract.kt` / `AccountViewModel.kt`, add destructive Delete Account CTA & `AlertDialog` in `AccountScreen.kt` + strings in `app/src/main/res/values/strings.xml`, and verify T001–T003 pass

## Phase 3: Reviews, Verification, Docs & PR

- [x] T007 Verify Clean Architecture boundaries, `android analyze`, `firebase emulators:exec --only firestore` (`firestore.rules.test.mjs`), `.\gradlew.bat assembleDebug assembleRelease bundleRelease testDebugUnitTest lintDebug spotlessCheck connectedDebugAndroidTest`, update `README.md` / `verification-matrix.md` / `specs/README.md`, commit cleanly on `feature/012-account-deletion`, push, and raise PR targeting `main`
