---

description: "Actionable TDD tasks for Feature 007 — Firebase Remote Data"
---

# Tasks: Firebase Remote Data

**Input**: Design documents from `specs/007-firebase-remote-data/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11. Every domain, data, contract, security-rule, and smoke test MUST start Red and reference `FR-xxx` / `USx`.

## Phase 1: Setup & Approved Dependency (`FR-011`, `AGENTS.md` §4)

**Purpose**: Wire `com.google.firebase:firebase-firestore` under the existing `firebase-bom:35.3.0` (once approved) without applying `com.google.gms.google-services` or committing secrets.

- [x] T001 Add `firebase-firestore` (`com.google.firebase:firebase-firestore`) to `gradle/libs.versions.toml` and `app/build.gradle.kts` under existing `firebase-bom:35.3.0` (`FR-002`, `FR-011`)

---

## Phase 2: Pure-Kotlin Remote Domain Contracts, Cursor Codec & Use Cases (`US1`, `US2`, `FR-001`–`FR-007`, `FR-012`–`FR-014`)

**Purpose**: Define pure-Kotlin remote task models, request/input validation, deterministic composite `(serverUpdatedAt, taskId)` cursor codec + deletion-recovery staleness detection, `TaskRemoteRepository`, and single-responsibility use cases.

### Tests for Domain Layer (Red First)

- [x] T002 [P] **Red/Test** (`FR-001`, `FR-004`, `FR-005`, `FR-014`, `US1`, `US2`): Add pure-Kotlin tests for `RemoteTaskValidator` covering valid/blank `ownerId`, `taskId`, `operationId`, `expectedRevision < 1`, invalid `pageSize`, and `TaskDraft` validation delegation in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/validation/RemoteTaskValidatorTest.kt`
- [x] T003 [P] **Red/Test** (`FR-012`, `FR-013`, `US1`, `SC-001`, `SC-006`): Add pure-Kotlin tests for `RemoteCursorCodec` verifying lossless encode/decode of `(serverUpdatedAtEpochSeconds, nanos, taskId)` (including special characters in `taskId`), `InvalidCursor` rejection, and `isStale(cursor, now, retentionHorizonDays)` detection for >30-day offline deletion recovery in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/codec/RemoteCursorCodecTest.kt`
- [x] T004 [P] **Red/Test** (`FR-001`–`FR-007`, `FR-012`–`FR-014`, `US1`, `US2`): Add `FakeTaskRemoteRepository.kt` and use-case tests verifying `CreateRemoteTaskUseCase`, `GetRemoteTaskUseCase`, `UpdateRemoteTaskUseCase`, `DeleteRemoteTaskUseCase`, `FetchRemoteTaskChangesUseCase`, and `FetchAllRemoteTasksUseCase` in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/RemoteTaskUseCasesTest.kt`

### Implementation for Domain Layer

- [x] T005 **Green/Implement** (`FR-001`–`FR-009`, `FR-012`–`FR-014`): Create pure-Kotlin remote models (`RemoteTaskRecord`, `RemoteTaskCursor`, `RemoteChangePage`, `RemoteSnapshotPage`, request models, `RemoteMutationOutcome`, `RemoteTaskError`) per `data-model.md` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/model/RemoteTaskModels.kt`
- [x] T006 **Green/Implement** (`FR-001`, `FR-004`, `FR-005`, `FR-012`–`FR-014`): Implement `RemoteTaskValidator` (`domain/validation/RemoteTaskValidator.kt`) and `RemoteCursorCodec` (`domain/codec/RemoteCursorCodec.kt`)
- [x] T007 **Green/Implement** (`FR-001`, `FR-002`, `FR-003`): Define `TaskRemoteRepository` (`domain/repository/TaskRemoteRepository.kt`) and single-action use cases (`CreateRemoteTaskUseCase`, `GetRemoteTaskUseCase`, `UpdateRemoteTaskUseCase`, `DeleteRemoteTaskUseCase`, `FetchRemoteTaskChangesUseCase`, `FetchAllRemoteTasksUseCase`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/`

---

## Phase 3: Firestore Data Layer, Contract Tests & Hilt Wiring (`US1`–`US3`, `FR-001`–`FR-014`)

**Purpose**: Implement `RemoteTaskDtoMapper`, `RemoteTaskErrorMapper`, `FirestoreTaskRemoteDataSource` (atomic transactions, `operationId` idempotency, `(serverUpdatedAt, id)` paginated change feed, full-snapshot recovery, safe `FirebaseNotConfigured` fallback), `FirestoreTaskRepository`, and Hilt DI bindings.

### Tests for Data Layer & Deletion-Recovery Contract (Red First)

- [x] T008 [P] **Red/Test** (`FR-003`, `FR-009`, `FR-011`, `SC-004`): Add tests for `RemoteTaskErrorMapper` verifying Firestore/Firebase/network/permission/unauthenticated/rate-limit/unavailable errors map to `RemoteTaskError` without leaking backend exceptions and rethrow `CancellationException` in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/remote/RemoteTaskErrorMapperTest.kt`
- [x] T009 [P] **Red/Test** (`FR-003`, `FR-008`, `FR-012`, `SC-004`): Add tests for `RemoteTaskDtoMapper` verifying round-trip DTO <-> `RemoteTaskRecord` mapping (active & tombstone tasks, `dueDate` ISO-8601, UTC timestamps) and rejection of missing/malformed fields, mismatched `ownerId`, invalid enums, or `revision < 1` as `RemoteTaskError.InvalidRemoteData` in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/remote/RemoteTaskDtoMapperTest.kt`
- [x] T010 [P] **Red/Test** (`FR-001`–`FR-014`, `US1`–`US3`, `SC-001`–`SC-006`): Build `InMemoryTaskRemoteDataSource` (enforcing exact Firestore transaction, revision, tombstone, composite-cursor, and owner-isolation rules) and write `FirestoreTaskRepositoryTest` verifying:
  - Create (`revision = 1`), get, update (`revision + 1`), tombstone delete (never hard-deleted), cross-owner isolation,
  - Stale-revision conflict returns `Conflict(remoteRecord)` without overwriting (for both update and tombstone delete),
  - Duplicate `create` and retried `update`/`delete` with same `operationId` return idempotent `Committed`, while different `operationId` on create returns `Conflict`,
  - Composite `(serverUpdatedAt, taskId)` pagination with multiple tasks sharing identical `serverUpdatedAt` across page boundaries skips zero records,
  - Deletion-recovery strategy: permanent tombstones survive >30-day offline cursor, AND when `retentionHorizonDays = 30` is supplied for a >30-day stale cursor, `requiresFullResync = true` + `fetchAllTasks` recovers authoritative snapshot cleanly,
  - `isConfigured == false` returns `RemoteTaskError.FirebaseNotConfigured` safely without throwing (`app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/remote/FirestoreTaskRepositoryTest.kt`)

### Implementation for Data Layer & DI

- [x] T011 **Green/Implement** (`FR-003`, `FR-009`): Implement `RemoteTaskDto`, `RemoteTaskDtoMapper`, `RemoteTaskErrorMapper`, and `TaskRemoteDataSource` interface in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/remote/`
- [x] T012 **Green/Implement** (`FR-001`–`FR-014`): Implement `FirestoreTaskRemoteDataSource` (`FirebaseApp.getApps(context)` check -> `FirebaseNotConfigured`; `runTransaction` atomic create/update/tombstone-delete with `operationId` idempotency; composite `(serverUpdatedAt, id)` `startAfter` query; `fetchAllTasks` snapshot pagination; `withContext(dispatcherProvider.io)`) and `FirestoreTaskRepository` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/remote/`
- [x] T013 **Green/Implement**: Bind `TaskRemoteDataSource` and `TaskRemoteRepository` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/di/TaskRemoteModule.kt`

---

## Phase 4: Firestore Security Rules, Composite Index & Emulator Test Suite (`US3`, `FR-008`, `FR-010`, `FR-012`)

**Purpose**: Author `firestore.rules`, `firestore.indexes.json`, `firebase.json`, and the automated `@firebase/rules-unit-testing` test suite (runnable when Firebase Emulator is available) covering owner isolation, immutable fields, monotonic revisions, server timestamp, field validation, hard-delete denial, and composite cursor queries.

- [x] T014 [P] **Red/Test** (`FR-008`, `FR-010`, `FR-012`, `US3`, `SC-003`): Create `tests/firestore-rules/package.json` and `tests/firestore-rules/firestore.rules.test.mjs` covering unauthenticated denial, cross-user read/write denial, owner/id/createdAt mutation denial, hard-delete denial, invalid field/enum/length denial, non-monotonic revision denial, `serverUpdatedAt != request.time` denial, and valid owner create/update/tombstone/composite-query allowance
- [x] T015 **Green/Implement** (`FR-008`, `FR-012`, `FR-013`): Write `firestore.rules`, `firestore.indexes.json` (`users/{userId}/tasks` composite index on `serverUpdatedAt` ASC + `id` ASC), and emulator-only `firebase.json` at repository root

---

## Phase 5: Android Runtime Smoke Verification, Consistency Audits, Tracker & PR (`SC-004`, `SC-005`)

**Purpose**: Verify Hilt injection & `FirebaseNotConfigured` fallback on Android runtime without `google-services.json`, audit Clean Architecture boundaries (`0` Firebase imports in `domain`/`presentation`), run all Gradle & emulator gates, and update `specs/README.md`.

- [x] T016 **Red/Green Instrumented Smoke** (`FR-011`, `SC-005`): Add instrumented smoke test `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/data/remote/FirestoreTaskRemoteDataSourceSmokeTest.kt` verifying real `FirestoreTaskRemoteDataSource` reports `isConfigured == false` and returns `RemoteTaskError.FirebaseNotConfigured` safely on Android runtime when `google-services.json` is absent
- [x] T017 Run `/speckit-analyze` across `spec.md`, `plan.md`, `tasks.md`, and implemented code; verify Clean Architecture boundaries (`0` Firebase/Firestore imports in `domain/` & `presentation/`), `anr-audit-and-fix` review (all Firestore work on `dispatcherProvider.io` via `.await()`), `android studio` / `android analyze`, all Gradle gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`), and `connectedDebugAndroidTest` on emulator
- [x] T018 Update `specs/README.md` on `feature/007-firebase-remote-data` marking Feature `006` `Done (Merged)` (`PR #8`) and Feature `007` `Done (PR Open)` with verified task/test counts ahead of the single feature commit and PR targeting `main`

---

## Dependencies & Execution Order

- **Phase 1 (Setup & Approved Dependency)** -> **Phase 2 (Pure-Kotlin Domain)** -> **Phase 3 (Firestore Data & Contract Tests)** -> **Phase 4 (Security Rules, Index & Emulator Suite)** -> **Phase 5 (Android Smoke, Audits, Tracker & PR)**.
- **Strict TDD Rule**: No implementation task (`T005`–`T007`, `T011`–`T013`, `T015`) begins until its preceding Red test task (`T002`–`T004`, `T008`–`T010`, `T014`) is written first.
