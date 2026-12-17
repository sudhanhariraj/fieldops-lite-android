# Research: Domain and Local Persistence (Feature 002)

**Feature**: `002-domain-local-persistence` | **Date**: 2026-12-17

## Decisions

### 1. Local Persistence Engine (Room)
- **Decision**: Use Jetpack Room `2.8.5` (latest stable release as of 2026-09-09) via `androidx.room:room-runtime`, `androidx.room:room-ktx`, `androidx.room:room-compiler` (KSP), and `androidx.room:room-testing` (`androidTestImplementation`).
- **Rationale**: Mandated by `AGENTS.md` §2 & §9 (Room with KSP, not kapt; exported schemas; no destructive migrations in production). `2.8.5` is the current stable release on `developer.android.com/jetpack/androidx/releases/room` and contains no alpha/beta/RC artifacts.
- **Alternatives considered**:
  - *SQLDelight*: Rejected because `AGENTS.md` explicitly specifies Room.
  - *DataStore / JSON files*: Rejected because relational indexing, atomic multi-table outbox transactions (`withTransaction`), and schema migrations are required for `FR-007`–`FR-010` and `FR-017`.

### 2. Schema Export & Migration Testing Strategy
- **Decision**: Configure KSP argument `room.schemaLocation` to `$projectDir/schemas` in `app/build.gradle.kts`, set `exportSchema = true` on `FieldOpsDatabase`, add `$projectDir/schemas` to `androidTest` assets, and test database persistence + DAOs + atomic transactions in `app/src/androidTest` using `Room.inMemoryDatabaseBuilder` and temp-file reopen tests. Never configure `fallbackToDestructiveMigration()` in production DI.
- **Rationale**: Satisfies `AGENTS.md` §9 and `FR-017` without adding Robolectric as a new unit-test dependency. Local unit tests (`app/src/test`, JUnit 5) cover domain use cases, validation, query evaluation, mappers, error mapping, and repository coordination with fakes.
- **Alternatives considered**:
  - *Robolectric in `testDebugUnitTest`*: Rejected to avoid introducing an unrequested test framework dependency and because the CI pipeline already runs `connectedDebugAndroidTest` on an emulator.

### 3. Date and Instant Representation (`FR-018`)
- **Decision**: Represent `dueDate` as `java.time.LocalDate?` (persisted in Room as ISO-8601 `YYYY-MM-DD` `TEXT`), and represent `createdAt`, `updatedAt`, and `deletedAt` as `java.time.Instant` (persisted in Room as UTC epoch milliseconds `Long`).
- **Rationale**:
  - `minSdk` is `28` (Android 9+), where `java.time.*` is natively available with no core library desugaring required.
  - `java.time` is part of the standard JDK, so `domain` remains pure Kotlin/JVM without Android, Room, or third-party date library dependencies.
  - `LocalDate` enforces calendar-date semantics without timezone or DST drift, while ISO-8601 `"YYYY-MM-DD"` strings remain human-readable and sort chronologically.
  - `Instant` preserves exact UTC instants across timezone changes.
- **Alternatives considered**:
  - *`kotlinx-datetime`*: Rejected because it would introduce a new external dependency when `java.time` is built into both JVM tests and Android API 28+.
  - *Epoch millis for `dueDate`*: Rejected because timezones and DST shifts can change which calendar day an instant represents.

### 4. Owner Partitioning & Anonymous Isolation (`FR-012`–`FR-016`)
- **Decision**: Model partition ownership in `domain` as a sealed interface `OwnerScope` with `OwnerScope.DeviceLocal` and `OwnerScope.Account(val accountId: String)`. Map `OwnerScope` in `data` to collision-proof storage keys (`"local:device"` vs `"account:$accountId"`). Enforce at both the domain repository/use-case boundary and the data-source transaction boundary that `DeviceLocal` mutations NEVER insert or update rows in `pending_changes` or `sync_metadata`.
- **Rationale**:
  - Type-safe `OwnerScope` eliminates magic strings in `domain` and `presentation`, prevents collisions between `"device_local"` and real account IDs, and guarantees that `DeviceLocal` tasks stay isolated after sign-in and never enter the remote sync outbox.
  - Retaining every `owner_key` partition untouched on logout or account switch preserves data safely until a later feature adds explicit user-consented import (Feature 004) or remote sync (Feature 006).
- **Alternatives considered**:
  - *Nullable `ownerId: String?`*: Rejected because `null` is easy to misuse in SQL equality checks (`owner_id = NULL` is always false in SQL) and blurs `DeviceLocal` vs invalid empty owner IDs.

### 5. Search, Filtering, and Deterministic Sorting (`FR-006`)
- **Decision**: Filter active owner rows in SQLite (`WHERE owner_key = :ownerKey AND deleted_at_epoch_ms IS NULL`) using an index on `(owner_key, deleted_at_epoch_ms)`, and apply search, status/priority filtering, and deterministic sorting through a single pure-Kotlin `TaskQueryEvaluator` in `domain`.
- **Rationale**:
  - SQLite `LIKE` is ASCII-only case-insensitive and treats `%`/`_` as wildcards, whereas Kotlin `contains(trimmedQuery, ignoreCase = true)` handles Unicode case folding and literal punctuation accurately.
  - Sharing one `TaskQueryEvaluator` guarantees 100% identical results across `RoomTaskRepository` and in-memory fakes with zero duplicated sorting/filtering code.
  - Null `dueDate` values are always placed last, and every sort option ends with deterministic tie-breakers down to `id ASC`.
- **Alternatives considered**:
  - *Dynamic SQL query builder (`SupportSQLiteQuery`)*: Rejected as unnecessary complexity prone to divergence from in-memory fake behavior.

### 6. Deterministic Outbox Reconciliation (`FR-009`, `FR-010`)
- **Decision**: Record task mutations and outbox updates inside a single `RoomDatabase.withTransaction` block. Use an atomic sequence generator (`MAX(sequence_number) + 1` or SQLite `AUTOINCREMENT` / sequence column) so rapid same-millisecond edits preserve strict order. Reconcile unstarted `PENDING` operations for the same `(owner_key, task_id)`:
  - `PENDING CREATE` + `Update/StatusChange` → coalesce snapshot into existing `PENDING CREATE` (`baseRevision = 0`).
  - `PENDING CREATE` + `Delete` → delete the unsent `PENDING CREATE` (remote never created it; local `deletedAt` tombstone remains).
  - No `PENDING` op + `Update/StatusChange` → insert `PENDING UPDATE` (`baseRevision = task.revision`).
  - `PENDING UPDATE` + `Update/StatusChange` → coalesce snapshot into existing `PENDING UPDATE` (preserving `baseRevision` and `operationId`).
  - (`PENDING UPDATE` or no `PENDING` op) on synced task + `Delete` → supersede with `PENDING DELETE` (`baseRevision = task.revision`, `deletedAt` snapshot).
- **Rationale**: Satisfies `FR-009`, `FR-010`, and `SC-003` ("one durable logical pending intent") while keeping `operationId` and `sequenceNumber` ready for Feature 006 idempotent sync.
- **Alternatives considered**:
  - *Append-only outbox without coalescing*: Rejected because multiple offline edits to the same task would multiply redundant remote writes and conflict checks, and deleting an unsent create would push a spurious remote delete.
