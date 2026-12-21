# Implementation Plan: Firebase Remote Data

**Branch**: `feature/007-firebase-remote-data` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/007-firebase-remote-data/spec.md](spec.md)

## Summary

Implement the user-scoped Firestore remote task store (`users/{userId}/tasks/{taskId}`) behind pure-Kotlin domain contracts in `feature/task/`, supporting atomic revision-checked mutations (`create`, `update`, `delete` tombstone) with `operationId` idempotency, deterministic `(serverUpdatedAt, taskId)` composite-cursor incremental change retrieval, full-snapshot deletion-recovery support, strict `firestore.rules` + composite index (`firestore.indexes.json`), safe `FirebaseNotConfigured` fallback when `app/google-services.json` is absent, and both always-run JVM contract tests and committed Firestore Emulator security-rules tests.

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**:
- Existing approved stack: Hilt (`2.61` KSP), Coroutines/Flow (`1.11.0`), `kotlinx-coroutines-play-services` (`1.11.0`), Firebase BoM (`35.3.0`), `firebase-auth`
- **New dependency (requires explicit approval per `AGENTS.md` §4)**: `com.google.firebase:firebase-firestore` (main non-`-ktx` module resolved via existing `firebase-bom:35.3.0` -> `27.3.0`)
- Explicitly NOT added: `com.google.gms.google-services` Gradle plugin (kept unapplied so builds/CI run cleanly without `app/google-services.json`), WorkManager (Feature `008`)
**Storage**: Cloud Firestore (`users/{userId}/tasks/{taskId}`) with zero Room schema changes (`FieldOpsDatabase` v1 unchanged)
**Testing**:
- Always-run JVM unit & contract tests (JUnit 5 + `kotlinx-coroutines-test`): validator, composite cursor codec, DTO/error mappers, repository + in-memory Firestore-contract store (atomic revision check, conflict snapshot, `operationId` idempotency, same-timestamp pagination, deletion-recovery >30-day cursor staleness + full snapshot), missing-Firebase fallback
- Committed Firestore Emulator security-rules & integration tests (`tests/firestore-rules/` with `@firebase/rules-unit-testing`) runnable locally when Node/Firebase CLI are available (not required for ordinary Gradle builds or existing GitHub CI)
**Target Platform**: Android (`minSdk 28`, `compileSdk 37`, `targetSdk 37`)
**Project Type**: Single `:app` Android module packaged by feature
**Constraints**: Pure Kotlin `domain` (zero Firebase/Firestore imports), zero Firebase exception leakage outside `data`, `>= 1` positive integer remote `revision`, client never hard-deletes remote documents, `google-services.json` never committed, `spotlessCheck` + `lintDebug` + `connectedDebugAndroidTest` clean

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Complies fully — official Firebase BoM `35.3.0` + main `firebase-firestore` artifact (no `-ktx`), `.await()` inside `DispatcherProvider.io`, KSP Hilt bindings, MVVM + Clean Architecture.
- **II. Test-First (NON-NEGOTIABLE)**: Enforced — Red failing tests written before every production class, mapped to `FR-001`–`FR-014` and `US1`–`US3`.
- **III. Clean Architecture Boundaries**: `feature/task/domain/` remains pure Kotlin (only `javax.inject.Inject`). `FirebaseFirestore`, `Timestamp`, `DocumentSnapshot`, `FirebaseFirestoreException` stay strictly inside `feature/task/data/remote/`.
- **IV. Spec-Driven Scope**: Strictly implements `FR-001`–`FR-014` (`create`, `get`, `update`, `delete` tombstone, paginated delta feed, paginated full snapshot, security rules, fallback). Excludes WorkManager sync orchestration (`008`) and conflict UI (`009`).
- **V. Verified Dependencies**: `firebase-bom:35.3.0` (`firebase-firestore` `27.3.0`) verified against official Firebase release notes (`2026`); flagged explicitly for user approval before editing `gradle/libs.versions.toml` / `app/build.gradle.kts`.
- **VI. Complete Features**: Handles unauthenticated, permission-denied, not-found, conflict, stale/invalid cursor, malformed remote document, network/service failures, and missing `google-services.json` fallback cleanly.
- **VII. Simplicity**: Extends `feature/task/` domain & data cleanly with zero new Gradle modules and zero Room schema changes, allowing Feature `008` (`feature/sync/`) to inject `TaskRemoteRepository` directly.

## Security Rules & App Check Note (`AGENTS.md` §10)

- `firestore.rules` enforces `request.auth != null && request.auth.uid == userId`, immutable `ownerId`/`id`/`createdAt`, `request.resource.data.serverUpdatedAt == request.time`, `revision == 1` on create, `revision == resource.data.revision + 1` on update, field validation (`title`, `description`, `priority`, `status`, `dueDate`, `deletedAt`, `lastOperationId`), strict allowed-key whitelisting, and `allow delete: if false`.
- Production Firebase Console setup should additionally enable **Firebase App Check** (per `AGENTS.md` §10) and keep `app/google-services.json` gitignored.

## Project Structure

### Documentation & Firebase Config (this feature)

```text
specs/007-firebase-remote-data/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── checklists/
│   └── requirements.md
└── tasks.md

firestore.rules
firestore.indexes.json
firebase.json
tests/firestore-rules/
├── package.json
└── firestore.rules.test.mjs
```

### Source Code & Tests (`:app`)

- **Dependencies**:
  - `gradle/libs.versions.toml` (`firebase-firestore` under `firebase-bom = "35.3.0"`)
  - `app/build.gradle.kts` (`implementation(libs.firebase.firestore)`)
- **Domain (`app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/`)**:
  - `model/RemoteTaskModels.kt` (`RemoteTaskRecord`, `RemoteTaskCursor`, `RemoteChangePage`, `RemoteSnapshotPage`, `RemoteCreateTaskRequest`, `RemoteUpdateTaskRequest`, `RemoteDeleteTaskRequest`, `RemoteMutationOutcome`, `RemoteTaskError`)
  - `validation/RemoteTaskValidator.kt` (validates `ownerId`, `taskId`, `operationId`, `expectedRevision >= 1L`, `TaskDraft` via `TaskValidator`, `pageSize`)
  - `codec/RemoteCursorCodec.kt` (pure-Kotlin deterministic `"v1:<sec>:<nanos>:<base64Id>"` cursor encode/decode + stale-cursor check against optional retention horizon)
  - `repository/TaskRemoteRepository.kt`
  - `usecase/` (`CreateRemoteTaskUseCase`, `GetRemoteTaskUseCase`, `UpdateRemoteTaskUseCase`, `DeleteRemoteTaskUseCase`, `FetchRemoteTaskChangesUseCase`, `FetchAllRemoteTasksUseCase`)
- **Data & DI (`app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/remote/`, `di/`)**:
  - `RemoteTaskDto.kt` (Firestore field names & raw document representation isolated to `data/remote/`)
  - `RemoteTaskDtoMapper.kt` (validates & converts Firestore snapshots <-> `RemoteTaskRecord`, enforcing `ownerId == expectedOwnerId`, valid enums, `revision >= 1L`, non-null `serverUpdatedAt`)
  - `RemoteTaskErrorMapper.kt` (maps `FirebaseFirestoreException` / `FirebaseException` / `IllegalStateException` to `RemoteTaskError` without leaking backend types; rethrows `CancellationException`)
  - `TaskRemoteDataSource.kt` (interface)
  - `FirestoreTaskRemoteDataSource.kt` (safe `FirebaseApp.getApps(context)` check -> `FirebaseNotConfigured`; `runTransaction` for atomic revision + `operationId` idempotency; `orderBy("serverUpdatedAt").orderBy("id").startAfter(...)` composite pagination; `fetchAllTasks` snapshot pagination; `withContext(dispatcherProvider.io)`)
  - `FirestoreTaskRepository.kt` (validates requests/cursors via `RemoteTaskValidator`/`RemoteCursorCodec` and delegates to `TaskRemoteDataSource`)
  - `di/TaskModule.kt` (or `TaskRemoteModule.kt`: `@Binds TaskRemoteDataSource`, `@Binds TaskRemoteRepository`)
- **Tests (`app/src/test/` & `app/src/androidTest/`)**:
  - `feature/task/domain/validation/RemoteTaskValidatorTest.kt`
  - `feature/task/domain/codec/RemoteCursorCodecTest.kt`
  - `feature/task/domain/FakeTaskRemoteRepository.kt` & `feature/task/domain/usecase/RemoteTaskUseCasesTest.kt`
  - `feature/task/data/remote/InMemoryTaskRemoteDataSource.kt` (contract test double mirroring Firestore transaction, revision, tombstone, composite cursor, and owner-isolation rules)
  - `feature/task/data/remote/RemoteTaskErrorMapperTest.kt`
  - `feature/task/data/remote/RemoteTaskDtoMapperTest.kt`
  - `feature/task/data/remote/FirestoreTaskRepositoryTest.kt` (covers `US1`–`US3`, `FR-001`–`FR-014`, same-timestamp pagination, race conflict, `operationId` idempotency, tombstone non-resurrection & >30-day recovery, and `FirebaseNotConfigured`)
  - `app/src/androidTest/.../feature/task/data/remote/FirestoreTaskRemoteDataSourceSmokeTest.kt` (verifies `FirebaseNotConfigured` fallback cleanly on Android runtime with absent `google-services.json` and Hilt wiring)

## Complexity Tracking

No Constitution or `AGENTS.md` exceptions required. One new dependency (`com.google.firebase:firebase-firestore` under existing `firebase-bom:35.3.0`) requires user approval per `AGENTS.md` §4 before editing Gradle files.
