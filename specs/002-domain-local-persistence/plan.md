# Implementation Plan: Domain and Local Persistence

**Branch**: `feature/002-domain-local-persistence` | **Date**: 2026-12-17 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `specs/002-domain-local-persistence/spec.md`

## Summary

Deliver the pure-Kotlin task domain layer (`feature/task/domain`) and durable Room-backed local persistence layer (`core/database`, `feature/task/data`, `feature/task/di`) inside the existing `:app` module. The design enforces strict `OwnerScope` partitioning between anonymous `DeviceLocal` tasks (which never generate remote sync outbox records and are never auto-transferred on sign-in) and per-account `Account(accountId)` partitions (which atomically record coalesced `PendingChange` outbox entries and `deletedAt` tombstones inside single Room transactions). Due dates use calendar `java.time.LocalDate` (`YYYY-MM-DD`, no timezone shift) while `createdAt`, `updatedAt`, and `deletedAt` use UTC `java.time.Instant`; domain validation (trimming, non-blank, 120/2,000 Unicode code point limits, raw enum/date validation) and deterministic query/sort evaluation live in pure Kotlin so every entry point shares identical rules.

## Technical Context

**Language/Version**: Kotlin `2.3.20`, Java 17 toolchain (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`)
**Primary Dependencies**:
- Existing in `gradle/libs.versions.toml`: Kotlin Coroutines (`1.11.0`), Hilt (`2.61` with KSP `2.3.15`), `javax.inject` (`1`)
- **New stable dependency (requires owner approval per `AGENTS.md` §4 before implementation)**: Jetpack Room `2.8.5` (stable, released 2026-09-09): `androidx.room:room-runtime`, `androidx.room:room-ktx`, `androidx.room:room-compiler` (KSP), `androidx.room:room-testing` (`androidTestImplementation`)
- Standard JDK `java.time.LocalDate` and `java.time.Instant` (built into Android API 26+, `minSdk = 28`, and JVM tests — zero extra date dependency)

**Storage**: Room SQLite (`FieldOpsDatabase`, `version = 1`, `exportSchema = true` to `app/schemas`, no destructive fallback migrations) with 3 tables: `tasks`, `pending_changes`, `sync_metadata`
**Testing**:
- Local unit tests (`app/src/test`, JUnit 5 `5.14.1` + `kotlinx-coroutines-test` + Turbine `1.2.1` + hand-written fakes): domain validation, query/sort evaluator, all domain use cases, mappers, error mapping, outbox reconciliation, and repository behavior
- Instrumented tests (`app/src/androidTest`, JUnit 4 / `AndroidJUnit4` + `androidx.room:room-testing`): real SQLite Room DAOs, `RoomLocalDataSource` atomic transactions, rollback on error, tombstone retention, owner isolation, and database close/reopen restart durability

**Target Platform**: Android API 28–37 (`:app` single-module Android application)
**Project Type**: Mobile (`:app` single-module Android application)
**Performance Goals**: Instant local reactive observation via Room `Flow` backed by `(owner_key, deleted_at_epoch_ms)` and `(owner_key, sequence_number)` SQLite indices; heavy query evaluation offloaded via injected `DispatcherProvider`
**Constraints**:
- Pure Kotlin `domain` (`java.time.*`, `kotlinx.coroutines.flow.*`, `javax.inject.Inject`, `AppOutcome` only — zero Android, Room, Compose, Hilt-Android, serialization, or Firebase types)
- ViewModels (Feature 003+) depend only on domain use cases, never repositories directly
- No destructive Room migrations in production (`AGENTS.md` §9, `FR-017`)
- `detekt` remains deferred until stable Kotlin 2.3 support exists (`AGENTS.md` §12)

**Scale/Scope**: Core domain + local persistence layer unblocking Features 003–008 (no UI screens or navigation changes in Feature 002)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Gate | Compliance | Notes |
|---|---|---|
| **I. AGENTS.md Is Binding** | PASS | Single `:app`, Kotlin-only, MVVM + Clean Architecture, Hilt KSP, Room with KSP + exported schemas + no destructive fallback, `minSdk 28`/`targetSdk 37` |
| **II. Test-First (NON-NEGOTIABLE)** | PASS | `tasks.md` orders failing test tasks before every implementation task, mapped to `FR-001`–`FR-018` and `US1`–`US4` |
| **III. Clean Architecture Boundaries** | PASS | `domain` is pure Kotlin; `data` depends on `domain`; Room entities/DAOs/converters stay strictly inside `core/database` and `feature/task/data`; exceptions mapped to `TaskError` |
| **IV. Spec-Driven Scope** | PASS | Strictly covers domain models, validation, query/sort, local Room persistence, atomic outbox, tombstones, sync metadata, and partition isolation; excludes UI, Firebase, auth UI, and WorkManager sync execution |
| **V. Verified Dependencies** | PASS (Pending Approval) | Verified latest stable Room `2.8.5` from official AndroidX release notes; explicitly flagged for owner approval prior to editing `gradle/libs.versions.toml` |
| **VI. Complete Features** | PASS | Feature 002 has no UI; covers offline, empty, invalid-input, interruption/failure, and partition-transition states across all domain & data tests |
| **VII. Simplicity** | PASS | Single `:app` module; shared `TaskValidator` and `TaskQueryEvaluator` in `domain` eliminate duplicate logic across production and fakes |
| **Quality Gates** | PASS | `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, and `connectedDebugAndroidTest` scheduled; `detekt` deferred per `AGENTS.md` |

*Post-Phase 1 Re-Check*: Data model (`data-model.md`), contracts (`contracts/task-domain-contracts.md`), and research (`research.md`) preserve pure Kotlin `domain`, atomic Room transactions, `DeviceLocal` outbox exclusion, and zero boundary violations.

## Project Structure

### Documentation (this feature)

```text
specs/002-domain-local-persistence/
├── spec.md                                 # Clarified specification
├── plan.md                                 # This file
├── research.md                             # Phase 0 architectural decisions
├── data-model.md                           # Phase 1 entities, constraints, Room schema
├── quickstart.md                           # Phase 1 validation guide
├── contracts/
│   └── task-domain-contracts.md            # Domain & local data source contracts
└── tasks.md                                # TDD task breakdown
```

### Source Code (repository root)

```text
gradle/libs.versions.toml                   # Add room = "2.8.5" + room-runtime/ktx/compiler/testing
app/build.gradle.kts                        # Add Room deps, ksp room.schemaLocation, androidTest schema assets
app/schemas/                                # Exported Room JSON schema directory (exportSchema = true)

app/src/main/kotlin/com/harid/fieldopslite/
├── core/
│   ├── common/
│   │   ├── AppOutcome.kt                   # Existing sealed outcome (Success / Failure)
│   │   ├── TimeProvider.kt                 # Pure Kotlin UTC Instant clock abstraction
│   │   ├── IdGenerator.kt                  # Pure Kotlin ID generator abstraction
│   │   ├── SystemTimeAndIdProviders.kt     # Production Instant.now() & UUID implementations
│   │   └── CommonModule.kt                 # Hilt bindings for TimeProvider & IdGenerator
│   └── database/
│       ├── FieldOpsDatabase.kt             # @Database(entities = [...], version = 1, exportSchema = true)
│       ├── RoomTypeConverters.kt           # LocalDate <-> ISO-8601 String, Instant <-> epoch millis
│       └── DatabaseModule.kt               # Provides FieldOpsDatabase & DAOs (no destructive fallback)
└── feature/task/
    ├── domain/
    │   ├── model/
    │   │   ├── OwnerScope.kt               # Sealed DeviceLocal / Account(accountId)
    │   │   ├── TaskPriority.kt             # LOW, MEDIUM, HIGH
    │   │   ├── TaskStatus.kt               # TODO, IN_PROGRESS, COMPLETED
    │   │   ├── Task.kt                     # Pure Kotlin immutable domain entity
    │   │   ├── TaskDraft.kt                # TaskDraft & TaskRawInput
    │   │   ├── TaskQuery.kt                # TaskQuery, TaskSortOption, SortDirection
    │   │   ├── PendingChange.kt            # PendingChange, PendingOperationType, PendingChangeStatus
    │   │   ├── SyncMetadata.kt             # Per-account sync progress metadata
    │   │   └── TaskError.kt                # Sealed validation, NotFound, StorageFailure errors
    │   ├── validation/
    │   │   └── TaskValidator.kt            # Domain validation (title trim/120, desc 2000, raw parsing, owner, rev)
    │   ├── query/
    │   │   └── TaskQueryEvaluator.kt       # Search, filter, deterministic sort with nulls-last & ID tie-breaker
    │   ├── repository/
    │   │   ├── TaskRepository.kt           # Pure Kotlin task read/write contract
    │   │   └── TaskOutboxRepository.kt     # Pure Kotlin pending change & sync metadata contract
    │   └── usecase/
    │       ├── ObserveTasksUseCase.kt
    │       ├── ObserveTaskByIdUseCase.kt
    │       ├── GetTaskByIdUseCase.kt
    │       ├── CreateTaskUseCase.kt
    │       ├── UpdateTaskUseCase.kt
    │       ├── UpdateTaskStatusUseCase.kt
    │       ├── DeleteTaskUseCase.kt
    │       └── ObservePendingChangesUseCase.kt
    ├── data/
    │   ├── local/
    │   │   ├── entity/
    │   │   │   ├── TaskEntity.kt
    │   │   │   ├── PendingChangeEntity.kt
    │   │   │   └── SyncMetadataEntity.kt
    │   │   └── dao/
    │   │       ├── TaskDao.kt
    │   │       ├── PendingChangeDao.kt
    │   │       └── SyncMetadataDao.kt
    │   ├── mapper/
    │   │   ├── OwnerScopeMapper.kt         # DeviceLocal <-> "local:device", Account(id) <-> "account:$id"
    │   │   ├── TaskEntityMapper.kt
    │   │   ├── PendingChangeEntityMapper.kt
    │   │   ├── SyncMetadataEntityMapper.kt
    │   │   └── PersistenceErrorMapper.kt   # Maps SQLiteException/IllegalStateException -> TaskError.StorageFailure
    │   ├── datasource/
    │   │   ├── TaskLocalDataSource.kt      # Interface enabling fast JUnit 5 repository tests
    │   │   ├── OutboxReconciler.kt         # Pure reconciliation helper shared / tested cleanly
    │   │   └── RoomTaskLocalDataSource.kt  # Atomic Room transaction + DAO implementation
    │   └── repository/
    │       ├── RoomTaskRepository.kt       # Implements TaskRepository via TaskLocalDataSource + TaskQueryEvaluator
    │       └── RoomTaskOutboxRepository.kt # Implements TaskOutboxRepository via TaskLocalDataSource
    └── di/
        └── TaskModule.kt                   # @Binds TaskLocalDataSource, TaskRepository, TaskOutboxRepository

app/src/test/kotlin/com/harid/fieldopslite/
└── feature/task/
    ├── domain/
    │   ├── FakeTaskRepository.kt
    │   ├── FakeTaskOutboxRepository.kt
    │   ├── FixedTestProviders.kt           # Deterministic FakeTimeProvider & FakeIdGenerator
    │   ├── validation/TaskValidatorTest.kt
    │   ├── query/TaskQueryEvaluatorTest.kt
    │   └── usecase/
    │       ├── CreateTaskUseCaseTest.kt
    │       ├── UpdateTaskAndStatusUseCaseTest.kt
    │       ├── DeleteTaskUseCaseTest.kt
    │       ├── ObserveAndGetTasksUseCaseTest.kt
    │       └── OwnershipIsolationUseCaseTest.kt
    └── data/
        ├── FakeTaskLocalDataSource.kt
        ├── mapper/TaskMappersAndErrorMapperTest.kt
        ├── datasource/OutboxReconcilerTest.kt
        └── repository/
            ├── RoomTaskRepositoryTest.kt
            └── RoomTaskOutboxRepositoryTest.kt

app/src/androidTest/kotlin/com/harid/fieldopslite/
└── feature/task/data/local/
    ├── RoomTypeConvertersAndSchemaTest.kt  # Schema export + LocalDate/Instant round-trip across timezones
    └── RoomTaskLocalDataSourceTest.kt      # Real SQLite atomic tx, rollback, tombstones, isolation, reopen restart
```

**Structure Decision**: Keep all task domain, data, and DI code under `feature/task/` and shared database/clock infrastructure under `core/database/` and `core/common/` inside the single `:app` module, ready for future Gradle module extraction if needed (`AGENTS.md` §1 & §5).

## Architecture & Behavior Details

1. **Local Ownership, Retention & Recovery Policy (`FR-012`–`FR-017`, `US4`)**:
   - `OwnerScope.DeviceLocal` maps to `"local:device"` and `OwnerScope.Account(id)` maps to `"account:${id.trim()}"` — preventing any key collision.
   - `DeviceLocal` mutations (`create`, `update`, `updateStatus`, `delete`) **never** write to `pending_changes` or `sync_metadata`. `TaskLocalDataSource` and `RoomTaskLocalDataSource` actively reject or guard against any outbox write under `DeviceLocal`.
   - Signing in simply changes the `OwnerScope` passed by callers (Feature 004+) from `DeviceLocal` to `Account(uid)`. No migration or transfer of `DeviceLocal` rows occurs automatically; `DeviceLocal` rows remain intact and queryable whenever `DeviceLocal` is requested.
   - Logout and account switching retain all `tasks`, tombstones (`deleted_at_epoch_ms`), `pending_changes`, and `sync_metadata` for every `owner_key` partition untouched on disk.
   - Recovery & durability: All Room write operations execute inside `database.withTransaction { ... }`, Room schemas are exported (`exportSchema = true`), and destructive fallback migrations are never enabled in `DatabaseModule`.

2. **Date Semantics & Domain Validation (`FR-005`, `FR-018`, `US3`)**:
   - `dueDate: LocalDate?` is serialized as ISO-8601 `"YYYY-MM-DD"` in SQLite, immune to DST or device timezone changes.
   - `createdAt`, `updatedAt`, and `deletedAt` are `java.time.Instant` stored as UTC epoch milliseconds.
   - `TaskValidator` enforces title trimming, non-blank title, `<= 120` Unicode code points for title, `<= 2,000` Unicode code points for description, non-negative revisions, valid `OwnerScope`, and strict raw enum/ISO-date parsing in pure Kotlin inside every mutating use case.

3. **Deterministic Querying & Outbox Coalescing (`FR-006`, `FR-009`, `FR-010`, `US1`, `US2`)**:
   - `TaskDao` streams only active (`deleted_at_epoch_ms IS NULL`) rows for the single requested `owner_key`.
   - `TaskQueryEvaluator` applies trimmed case-insensitive search across `title` and `description`, status/priority set filters, and deterministic sorting (`CREATED_AT` default DESC, `DUE_DATE` default ASC with nulls always last, `PRIORITY` default DESC) ending with `id ASC` tie-breaking.
   - `OutboxReconciler` + `RoomTaskLocalDataSource` atomically coalesce consecutive `PENDING` updates, coalesce updates into unsent `PENDING CREATE`, replace `PENDING UPDATE` with `PENDING DELETE` on delete, and cancel unsent `PENDING CREATE` when deleted offline (while retaining the local `deletedAt` tombstone).

## Complexity Tracking

No Constitution violations. One new stable library group (`androidx.room` `2.8.5`, explicitly required by `AGENTS.md` §2 & §9 for local persistence) is requested for owner approval before implementation.
