# Implementation Plan: Account Deletion and Remote Data Erasure

**Branch**: `feature/012-account-deletion` | **Date**: 2026-12-22 | **Spec**: [spec.md](./spec.md)

## Summary

Add full end-to-end account deletion from `AccountScreen` while keeping `Feature 006`'s offline sign-out partition retention intact. Before any deletion begins, `DeleteAccountUseCase` verifies `AuthSession.Authenticated` and re-authenticates with the user's current password (`EmailAuthProvider.getCredential` -> `user.reauthenticate`), cancels WorkManager & active single-flight sync for that account, executes owner-gated batched remote task erasure under `/users/{ownerId}` (`firestore.rules` permits hard-deletes ONLY when `/users/{userId}.data.accountDeletionPending == true`, preserving `allow delete: if false` for all normal task mutations), deletes the Firebase Auth user, and finally runs a single Room transaction purging `tasks`, `pending_changes`, `sync_metadata`, and `task_conflicts` exclusively for the deleted `ownerKey`.

## Technical Context

- **Architecture**: MVVM + Clean Architecture (`AGENTS.md` §5)
  - `feature/auth/domain/usecase/DeleteAccountUseCase`: pure-Kotlin orchestrator depending only on domain interfaces (`AuthRepository`, `TaskRemoteRepository`, `SyncRepository`, `AuthValidator`). Zero cross-feature `data`/`presentation` imports.
  - `feature/auth/data` & `feature/task/data` & `feature/sync/data`: Firebase SDK + Room transactions isolated inside data sources/stores.
  - `feature/auth/presentation`: `AccountUiState`, `AccountUiEvent`, `AccountViewModel` observing pending + conflict counts; `AccountScreen` elevated `surfaceContainerLowest` delete confirmation dialog (`AGENTS.md` §6).
- **Security Rules**: `firestore.rules` + `tests/firestore-rules/firestore.rules.test.mjs` updated and verified against Firebase Emulator.
- **No New Dependencies**: Uses existing Firebase Auth, Firestore, Room, WorkManager, Compose M3.

## Constitution Check

- **Principle I (`AGENTS.md`)**: Pure Kotlin `domain`, no cross-feature `data`/`presentation` imports, `CancellationException` rethrown, JUnit 5 + fakes/Turbine + `connectedDebugAndroidTest` + `firestore.rules.test.mjs`.
- **Principle II (Test-First)**: Every layer's tests (`T001`–`T003`) written Red first before production code (`T004`–`T006`).
- **Principle III (Boundaries)**: Cross-feature operations pass strictly through domain repository contracts (`AuthRepository`, `TaskRemoteRepository`, `SyncRepository`).
- **Principle VI (Complete Features)**: Covers loading/deleting spinner, password visibility, inline error states, pending/conflict count warnings, `FirebaseNotConfigured` fallback, offline refusal, accessibility, light/dark/large-font Compose previews.
