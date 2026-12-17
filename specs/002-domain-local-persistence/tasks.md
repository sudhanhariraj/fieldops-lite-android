---
description: "TDD task list for 002-domain-local-persistence"
---

# Tasks: Domain and Local Persistence

**Input**: Design documents from `specs/002-domain-local-persistence/`
**Prerequisites**: `spec.md` (clarified), `plan.md`, `research.md`, `data-model.md`, `contracts/task-domain-contracts.md`, `quickstart.md`

**Tests**: Mandatory per Constitution Principle II (Test-First) and `AGENTS.md` §11. Every implementation task is immediately preceded by its failing test task and maps to requirement/story IDs (`FR-*`, `US*`, `SC-*`).

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story / requirement traceability (`US1`–`US4`, `FR-*`, `SC-*`)

---

## Phase 1: Setup (Approved Dependencies & Schema Config)

**Purpose**: Configure approved Room `2.8.5` dependency and schema export infrastructure (`AGENTS.md` §4 & §9, `FR-017`).

- [x] T001 Add approved stable Room `2.8.5` (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing`) to `gradle/libs.versions.toml` and `app/build.gradle.kts`, configure KSP `room.schemaLocation` to `$projectDir/schemas`, and include `$projectDir/schemas` in `androidTest` assets (`FR-017`)

---

## Phase 2: Foundational (Core Abstractions, Domain Models & Contracts)

**Purpose**: Establish pure-Kotlin time/ID abstractions, domain models, repository contracts, and unit test fakes before user story TDD cycles.

- [x] T002 [P] Implement pure-Kotlin `TimeProvider`, `IdGenerator`, `SystemTimeAndIdProviders`, and Hilt `CommonModule` in `app/src/main/kotlin/com/harid/fieldopslite/core/common/` (`FR-001`, `FR-018`)
- [x] T003 [P] Create pure-Kotlin domain models in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/model/`: `OwnerScope` (citing `OwnerScope.Account.accountId` in `data-model.md`), `TaskPriority`, `TaskStatus`, `Task` (citing `Task.id`, `Task.ownerScope`, `Task.title`, `Task.description`, `Task.priority`, `Task.status`, `Task.dueDate`, `Task.createdAt`, `Task.updatedAt`, `Task.deletedAt`, `Task.revision` in `data-model.md`), `TaskDraft`, `TaskRawInput`, `TaskQuery` (citing `TaskQuery.searchQuery`, `TaskQuery.statuses`, `TaskQuery.priorities`, `TaskQuery.sortBy`, `TaskQuery.sortDirection` in `data-model.md`), `PendingChange` (citing `PendingChange.operationId`, `PendingChange.ownerScope`, `PendingChange.taskId`, `PendingChange.operationType`, `PendingChange.baseRevision`, `PendingChange.sequenceNumber`, `PendingChange.title`, `PendingChange.description`, `PendingChange.priority`, `PendingChange.status`, `PendingChange.dueDate`, `PendingChange.deletedAt`, `PendingChange.createdAt`, `PendingChange.updatedAt`, `PendingChange.attemptCount`, `PendingChange.syncStatus` in `data-model.md`), `SyncMetadata` (citing `SyncMetadata.ownerScope`, `SyncMetadata.lastSuccessfulSyncAt`, `SyncMetadata.remoteCursor`, `SyncMetadata.updatedAt` in `data-model.md`), and `TaskError` (`FR-001`–`FR-003`, `FR-005`, `FR-006`, `FR-008`–`FR-013`, `FR-018`)
- [x] T004 [P] Define pure-Kotlin `TaskRepository` and `TaskOutboxRepository` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/repository/` and `TaskLocalDataSource` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/datasource/TaskLocalDataSource.kt` per `contracts/task-domain-contracts.md` (`FR-004`, `FR-006`, `FR-009`, `FR-012`)
- [x] T005 Create shared unit test fixtures (`FixedTestProviders`, `FakeTaskRepository`, `FakeTaskOutboxRepository`, `FakeTaskLocalDataSource`) under `app/src/test/kotlin/com/harid/fieldopslite/feature/task/` (depends on T002–T004)

**Checkpoint**: Foundation contracts ready — TDD user story cycles can begin.

---

## Phase 3: User Story 3 - Reject Invalid Task Data Safely (Priority: P1) 🎯 Domain Guardrails

**Goal**: Enforce all input validation in the pure-Kotlin domain layer and map storage exceptions safely to domain errors without corrupting existing data.

**Independent Test**: Submit blank/whitespace titles, over-length Unicode text, invalid raw enums/dates, invalid owner scopes, negative revisions, and simulated SQLite failures; verify domain errors and unchanged saved state.

### Tests for User Story 3 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T006 [P] [US3] Write failing JUnit 5 tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/validation/TaskValidatorTest.kt` covering title whitespace trimming, blank title rejection, 120-character title & 2,000-character description Unicode code point boundaries (including surrogate-pair emojis), empty descriptions, invalid raw priority/status/dueDate parsing, invalid `OwnerScope.Account` blank IDs, and negative revisions (`FR-005`, `FR-011`, `FR-018`, `US3`, `SC-004`)
- [x] T007 [P] [US3] Write failing JUnit 5 tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/mapper/TaskMappersAndErrorMapperTest.kt` covering entity/domain round-trips (calendar `LocalDate` ISO-8601, UTC `Instant` epoch millis, collision-proof `OwnerScope` key mapping) and mapping `SQLiteException`/`IllegalStateException` to `TaskError.StorageFailure` without leaking storage framework types (`FR-001`, `FR-011`, `FR-012`, `FR-018`, `US3`)

### Implementation for User Story 3

- [x] T008 [P] [US3] Implement pure-Kotlin `TaskValidator` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/validation/TaskValidator.kt` enforcing `Task.title`, `Task.description`, `Task.priority`, `Task.status`, `Task.dueDate`, `Task.revision`, and `OwnerScope.Account.accountId` constraints from `data-model.md` (`FR-005`, `FR-011`, `FR-018`, `US3`)
- [x] T009 [P] [US3] Implement `OwnerScopeMapper`, `TaskEntityMapper`, `PendingChangeEntityMapper`, `SyncMetadataEntityMapper`, and `PersistenceErrorMapper` under `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/mapper/` (`FR-001`, `FR-011`, `FR-012`, `FR-018`, `US3`)

**Checkpoint**: Domain validation and data/error mapping pass independently.

---

## Phase 4: User Story 1 - Keep a Personal Task Record (Priority: P1) 🎯 MVP

**Goal**: Support offline task creation, editing, status changes, soft deletion (tombstones), atomic coalesced outbox recording for authenticated accounts, and restart-durable Room persistence.

**Independent Test**: Run domain use cases, outbox reconciler, repository tests, and real SQLite Room reopen tests offline; verify immediate visibility, invalid-save non-mutation, atomic rollback, tombstones, and restart durability.

### Tests for User Story 1 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T010 [P] [US1] Write failing JUnit 5 tests in `CreateTaskUseCaseTest.kt`, `UpdateTaskAndStatusUseCaseTest.kt`, and `DeleteTaskUseCaseTest.kt` under `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/` covering offline create/update/status-change/delete, domain validation preserving prior valid tasks, `NotFound` on missing/deleted tasks, and `LocalDate` vs UTC `Instant` assignment (`FR-001`–`FR-005`, `FR-008`, `FR-011`, `FR-018`, `US1`, `US3`, `SC-001`, `SC-004`)
- [x] T011 [P] [US1] Write failing JUnit 5 tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/datasource/OutboxReconcilerTest.kt` verifying deterministic `sequenceNumber` ordering, `CREATE + UPDATE` coalescing, `UPDATE + UPDATE` coalescing, `DELETE` superseding `UPDATE`, `DELETE` cancelling unsent `CREATE` while keeping local tombstone, and zero outbox emission for `DeviceLocal` (`FR-008`–`FR-010`, `FR-014`, `US1`, `US4`, `SC-003`)
- [x] T012 [P] [US1] Write failing JUnit 5 tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/data/repository/RoomTaskRepositoryTest.kt` and `RoomTaskOutboxRepositoryTest.kt` verifying atomic mutations via `FakeTaskLocalDataSource`, storage exception mapping to `TaskError.StorageFailure`, pending outbox queries, and `SyncMetadata` persistence (`FR-004`, `FR-007`–`FR-011`, `US1`, `US3`, `SC-001`, `SC-003`)

### Implementation for User Story 1

- [x] T013 [US1] Implement `CreateTaskUseCase`, `UpdateTaskUseCase`, `UpdateTaskStatusUseCase`, and `DeleteTaskUseCase` under `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/` (depends on T008, T010; citing `Task.id`, `Task.ownerScope`, `Task.title`, `Task.description`, `Task.priority`, `Task.status`, `Task.dueDate`, `Task.createdAt`, `Task.updatedAt`, `Task.deletedAt`, `Task.revision` in `data-model.md`) (`FR-001`–`FR-005`, `FR-008`, `FR-011`, `FR-018`, `US1`)
- [x] T014 [US1] Implement `OutboxReconciler` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/datasource/OutboxReconciler.kt` (depends on T011; citing `PendingChange.operationId`, `PendingChange.ownerScope`, `PendingChange.taskId`, `PendingChange.operationType`, `PendingChange.baseRevision`, `PendingChange.sequenceNumber`, `PendingChange.title`, `PendingChange.description`, `PendingChange.priority`, `PendingChange.status`, `PendingChange.dueDate`, `PendingChange.deletedAt`, `PendingChange.createdAt`, `PendingChange.updatedAt`, `PendingChange.attemptCount`, `PendingChange.syncStatus` in `data-model.md`) (`FR-009`, `FR-010`, `FR-014`, `US1`)
- [x] T015 [US1] Implement Room entities (`TaskEntity`, `PendingChangeEntity`, `SyncMetadataEntity`), DAOs (`TaskDao`, `PendingChangeDao`, `SyncMetadataDao`), `RoomTypeConverters`, `FieldOpsDatabase` (`exportSchema = true`, no destructive fallback), `DatabaseModule`, `RoomTaskLocalDataSource`, `RoomTaskRepository`, `RoomTaskOutboxRepository`, and `TaskModule` under `core/database/` and `feature/task/` (depends on T009, T012, T014; citing `SyncMetadata.ownerScope`, `SyncMetadata.lastSuccessfulSyncAt`, `SyncMetadata.remoteCursor`, `SyncMetadata.updatedAt` in `data-model.md`) (`FR-007`–`FR-012`, `FR-017`, `FR-018`, `US1`)

### Instrumented Persistence & Restart Verification for User Story 1

- [x] T016 [US1] Write and pass instrumented SQLite tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/data/local/RoomTypeConvertersAndSchemaTest.kt` and `RoomTaskLocalDataSourceTest.kt` verifying exported Room schema, `LocalDate` invariance across device timezones/DST, atomic `withTransaction` rollback on failure, deletion tombstones, and persistence across file-backed database close/reopen (`FR-007`–`FR-010`, `FR-017`, `FR-018`, `US1`, `SC-002`, `SC-003`)

**Checkpoint**: User Story 1 durable offline persistence, tombstones, and atomic outbox work end-to-end.

---

## Phase 5: User Story 2 - Find and Organize Tasks (Priority: P2)

**Goal**: Provide reactive task observation, case-insensitive title/description search, status/priority filtering, and deterministic sorting with missing due dates last and equal-value tie-breakers.

**Independent Test**: Seed tasks with varied text, statuses, priorities, equal sort keys, and `null` due dates; verify live observation flows, search/filter combinations, and deterministic sorting in both directions.

### Tests for User Story 2 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T017 [P] [US2] Write failing JUnit 5 tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/query/TaskQueryEvaluatorTest.kt` covering tombstone exclusion, trimmed case-insensitive search (including `%`/`_` literals and Unicode), status/priority filters, `CREATED_AT` / `DUE_DATE` / `PRIORITY` sorting in default and reversed directions, null `dueDate` always placed last, and deterministic `Task.id` tie-breaking (`FR-006`, `FR-008`, `FR-018`, `US2`, `SC-005`)
- [x] T018 [P] [US2] Write failing Turbine tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveAndGetTasksUseCaseTest.kt` verifying reactive emissions on task mutations, `ObserveTaskByIdUseCase` / `GetTaskByIdUseCase` (`NotFound` on deleted/missing), and `ObservePendingChangesUseCase` (`FR-004`, `FR-006`, `FR-008`, `US2`, `SC-001`, `SC-005`)

### Implementation for User Story 2

- [x] T019 [US2] Implement pure-Kotlin `TaskQueryEvaluator` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/query/TaskQueryEvaluator.kt` citing `TaskQuery.searchQuery`, `TaskQuery.statuses`, `TaskQuery.priorities`, `TaskQuery.sortBy`, `TaskQuery.sortDirection`, `Task.dueDate`, `Task.deletedAt`, `Task.id` in `data-model.md`, and integrate it in `RoomTaskRepository.observeTasks` (`FR-006`, `FR-008`, `FR-018`, `US2`)
- [x] T020 [US2] Implement `ObserveTasksUseCase`, `ObserveTaskByIdUseCase`, `GetTaskByIdUseCase`, and `ObservePendingChangesUseCase` under `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/` (`FR-004`, `FR-006`, `FR-012`, `US2`)

**Checkpoint**: Reactive observation, search, filtering, and deterministic sorting pass independently.

---

## Phase 6: User Story 4 - Keep Device-Local and Account Partitions Isolated (Priority: P1)

**Goal**: Guarantee strict isolation between `DeviceLocal` and authenticated `Account` partitions, zero outbox entries for `DeviceLocal`, zero automatic migration on sign-in, and non-destructive retention on logout/account switch.

**Independent Test**: Mutate `DeviceLocal`, Account A, and Account B partitions across sign-in/logout/switch sequences; assert zero outbox entries for `DeviceLocal`, zero cross-partition leaks, and zero lost or reassigned records.

### Tests for User Story 4 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T021 [US4] Write failing isolation & retention tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/OwnershipIsolationUseCaseTest.kt` and extend `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/data/local/RoomTaskLocalDataSourceTest.kt` covering: (a) `DeviceLocal` create/update/delete generating zero `PendingChange` rows; (b) sign-in to `Account("user-a")` keeping `DeviceLocal` tasks intact and invisible to Account A; (c) Account A vs Account B task, tombstone, outbox, and sync metadata isolation; and (d) logout (`Account` -> `DeviceLocal`) and account switch retaining all tasks and pending changes without silent deletion or reassignment (`FR-012`–`FR-017`, `US4`, `SC-003`, `SC-006`)

### Implementation for User Story 4

- [x] T022 [US4] Audit and harden `OwnerScope` partition guards in `TaskValidator`, `RoomTaskLocalDataSource`, `RoomTaskRepository`, and `RoomTaskOutboxRepository` so all `T021` unit and instrumented isolation/retention assertions pass (`FR-012`–`FR-017`, `US4`)

**Checkpoint**: All four user stories (`US1`–`US4`) and partition safety invariants pass independently.

---

## Phase 7: Polish, Boundary Verification & Quality Gates

**Purpose**: Verify Clean Architecture boundaries, requirement-to-test traceability, and all Definition of Done checks (`AGENTS.md` §12).

- [x] T023 Verify pure-Kotlin `domain` boundary (zero Android, Room, Compose, Hilt-Android, serialization, or Firebase imports under `feature/task/domain/`), validate `quickstart.md`, confirm every `FR-001`–`FR-018` and `SC-001`–`SC-006` maps to named passing tests, and run `./gradlew.bat assembleDebug`, `./gradlew.bat testDebugUnitTest`, `./gradlew.bat lintDebug`, `./gradlew.bat spotlessCheck`, and `./gradlew.bat connectedDebugAndroidTest`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Must complete first (Room dependencies + schema config).
- **Phase 2 (Foundational)**: Depends on Phase 1 — blocks all user story phases.
- **Phase 3 (US3 — Domain Validation & Mappers)**: Depends on Phase 2 — provides `TaskValidator` and data mappers used by US1/US2/US4.
- **Phase 4 (US1 — Durable Lifecycle & Outbox)**: Depends on Phase 3.
- **Phase 5 (US2 — Observation, Search, Filter & Sort)**: Depends on Phase 4 (`RoomTaskRepository`, `TaskDao`).
- **Phase 6 (US4 — Partition Isolation & Safe Retention)**: Depends on Phases 4 and 5 (verifies end-to-end isolation across all repositories and Room DAOs).
- **Phase 7 (Polish & Gates)**: Depends on all phases complete.

### Within Each User Story

- Test tasks MUST be written and observed failing before their paired implementation task (`T006`/`T007` → `T008`/`T009`, `T010`–`T012` → `T013`–`T015`, `T017`–`T018` → `T019`–`T020`, `T021` → `T022`).
- Run affected unit/instrumented tests after every green step and full Definition of Done gates after each story.

### Parallel Opportunities

- `T002`, `T003`, and `T004` touch separate files and can run in parallel.
- `T006` and `T007` (and then `T008` and `T009`) can run in parallel.
- `T010`, `T011`, and `T012` can run in parallel.
- `T017` and `T018` can run in parallel.
