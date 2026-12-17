# Feature Specification: Domain and Local Persistence

**Feature Branch**: `002-domain-local-persistence`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Define task behavior and durable, offline local task management, including atomic recording of changes that will later need synchronization.

## Clarifications

### Session 2026-12-17

- Q: Can a user create and manage tasks before signing in, and what happens to tasks and pending changes on sign-in, logout, or account switch? → A: Option A — Allow pre-sign-in tasks in a dedicated device-local partition (`DeviceLocal`) that never generates remote sync outbox operations. Signing in keeps anonymous tasks available and isolated in `DeviceLocal` without automatically claiming, transferring, or uploading them (explicit user-consented import may be considered later in Feature 004). Logout and account switching retain each account's tasks, tombstones, and pending changes in its own isolated partition without silently deleting or reassigning them.
- Q: Are task due dates calendar dates or instants with a time and timezone? → A: Option A — Calendar dates only (`YYYY-MM-DD`, no time-of-day or timezone conversion) so daylight-saving transitions and timezone travel never shift a task's due day; `createdAt`, `updatedAt`, and `deletedAt` remain exact UTC instants.
- Q: What trimming and maximum length rules should apply to task titles and descriptions? → A: Option A — Trim leading/trailing whitespace on titles before validating non-blank; enforce a maximum of 120 Unicode characters (code points) for title and 2,000 Unicode characters (code points) for description (empty description allowed), enforced in the domain layer.
- Q: What ordering should each required sort mode (creation date, due date, priority) produce? → A: Option A — Default to newest first for creation date, earliest first for due date (with missing due dates always placed last), and `HIGH` → `MEDIUM` → `LOW` for priority, with optional ascending/descending direction and deterministic tie-breaking down to stable task ID when primary values are equal or null.

## User Scenarios & Testing

### User Story 1 - Keep a personal task record (Priority: P1)

As a user, I can create, view, edit, complete, and delete tasks without network access, and my changes remain available after restarting the app.

**Why this priority**: Durable local task management is the core value and foundation for offline-first use.

**Independent Test**: With networking unavailable, create and edit a valid task, reopen local persistence, and verify the current task state, timestamps, revision, and outbox/tombstone invariants.

**Acceptance Scenarios**:

1. **Given** no network connection, **When** I create a valid task, **Then** it is persisted and observable to the app immediately with valid timestamps and revision.
2. **Given** a saved task, **When** I edit its fields or status, **Then** subsequent task observations show the updated values and updated timestamp, and (for authenticated owners) an atomic pending change intent is recorded.
3. **Given** a task I choose to delete, **When** deletion completes, **Then** it is excluded from normal task results while preserving a `deletedAt` tombstone and reconciling any earlier pending outbox intents deterministically.
4. **Given** committed tasks, tombstones, and pending changes, **When** local persistence is closed and reopened (simulating app restart), **Then** all committed state remains intact without data loss.

### User Story 2 - Find and organize tasks (Priority: P2)

As a user, I can observe tasks, search them, and request status/priority filters and supported sort orders.

**Why this priority**: Users need predictable access to their growing task collection.

**Independent Test**: Seed tasks with differing text, statuses, priorities, equal sort values, and missing due dates; verify live observation, case-insensitive search, filtering, and deterministic ordering across all sort modes and directions.

**Acceptance Scenarios**:

1. **Given** several tasks, **When** I observe tasks and a task is added, edited, or deleted, **Then** observers emit updated results without requiring an app restart.
2. **Given** tasks with different titles and descriptions, **When** I search with mixed case or surrounding whitespace, **Then** only matching non-deleted tasks for the active owner are returned.
3. **Given** status/priority filters and a sort mode (`CREATED_AT`, `DUE_DATE`, or `PRIORITY`), **When** I request results, **Then** only matching non-deleted tasks are returned in deterministic order with missing due dates placed last and equal sort values tie-broken deterministically.

### User Story 3 - Reject invalid task data safely (Priority: P1)

As a user, invalid task input is rejected with a recognizable domain outcome and does not corrupt saved data.

**Why this priority**: Data validation is required at the domain layer for every task entry point, not only the UI.

**Independent Test**: Submit blank/whitespace titles, over-length titles/descriptions, and invalid status/priority/date/owner/revision values directly through domain use cases; verify domain error outcomes and preservation of prior valid data.

**Acceptance Scenarios**:

1. **Given** a blank or whitespace-only title, **When** I create or update a task through the domain layer, **Then** the action fails with a domain validation error and existing saved data is unchanged.
2. **Given** a title exceeding 120 Unicode characters or a description exceeding 2,000 Unicode characters (measured after title trimming), **When** I save a task, **Then** the save is rejected with a domain validation error and existing data is unchanged.
3. **Given** an invalid status, priority, calendar due date, owner scope, or storage failure, **When** I save or update a task, **Then** the action returns a domain-level error outcome without exposing storage framework exceptions.

### User Story 4 - Keep device-local and account partitions isolated (Priority: P1)

As a user who may use the app before signing in or share a device across sign-in/logout flows, my anonymous device-local tasks and each account's tasks and pending operations stay strictly isolated and safely retained.

**Why this priority**: Cross-account data exposure, accidental upload of anonymous tasks, or silent data loss on logout/account switch are critical reliability and privacy failures.

**Independent Test**: Create tasks under `DeviceLocal`, Account A, and Account B; verify outbox generation, query isolation, sign-in non-transfer, and logout/account-switch retention.

**Acceptance Scenarios**:

1. **Given** tasks created, updated, or deleted in the `DeviceLocal` partition before sign-in, **When** mutations complete, **Then** zero remote synchronization outbox operations are recorded for `DeviceLocal`.
2. **Given** existing `DeviceLocal` tasks, **When** an authenticated account (Account A) becomes active, **Then** `DeviceLocal` tasks do not appear in Account A's queries or pending outbox and remain intact in `DeviceLocal`.
3. **Given** tasks, tombstones, and pending operations for Account A, **When** Account B becomes active or the session logs out to `DeviceLocal`, **Then** Account A's tasks and pending changes remain retained in Account A's partition, are never deleted or reassigned, and are invisible to Account B and `DeviceLocal`.

## Requirements

### Functional Requirements

- **FR-001**: A task MUST have a stable identifier (`id`), explicit owner scope (`ownerScope`), trimmed title, optional description (defaulting to empty), priority, status, optional calendar due date, creation UTC instant (`createdAt`), update UTC instant (`updatedAt`), optional deletion UTC instant (`deletedAt`), and non-negative integer revision (`revision`).
- **FR-002**: Task priority MUST be one of `LOW`, `MEDIUM`, or `HIGH`.
- **FR-003**: Task status MUST be one of `TODO`, `IN_PROGRESS`, or `COMPLETED`.
- **FR-004**: The system MUST support creating, reading, updating, changing status, and deleting tasks while offline.
- **FR-005**: Domain use cases MUST validate task data in the domain layer (not only in UI): trim leading/trailing whitespace on titles before checking non-blank, reject blank titles, enforce a maximum of 120 Unicode characters (code points) for titles and 2,000 Unicode characters (code points) for descriptions, allow empty descriptions, and reject invalid status, priority, calendar due date, owner scope, or negative revision values without altering any previously saved valid task.
- **FR-006**: The system MUST expose reactive task observation, case-insensitive substring search across title and description, status and priority filtering, and deterministic sorting by creation date (default newest first), due date (default earliest first, missing due dates always placed last), and priority (default `HIGH` → `MEDIUM` → `LOW`), with optional ascending/descending direction and deterministic tie-breaking down to stable task ID when primary sort values are equal or null.
- **FR-007**: Task data, tombstones, pending outbox operations, and sync metadata MUST remain available after application restart.
- **FR-008**: Deletion MUST preserve a `deletedAt` tombstone record on the task (excluded from normal active task queries) so a later remote update cannot silently restore the task.
- **FR-009**: For authenticated owner scopes (`OwnerScope.Account`), every task creation, update, status change, or deletion requiring remote synchronization MUST record the task mutation and its pending synchronization intent atomically in a single transaction.
- **FR-010**: Multiple unsynchronized changes to the same task MUST be handled in a deterministic sequence order: consecutive `PENDING` updates coalesce safely, updates on an unsent `PENDING CREATE` coalesce into the `CREATE`, a deletion of a synced task supersedes earlier `PENDING UPDATE` intents with a `PENDING DELETE`, and a deletion of a never-synced `PENDING CREATE` reconciles cleanly by cancelling the unsent `CREATE` while preserving the local tombstone.
- **FR-011**: Expected validation, missing-task, and persistence failures MUST be returned as domain-level error outcomes (`AppOutcome.Failure<TaskError>`) and MUST NOT leak storage framework exceptions (`SQLiteException`, etc.) to callers.
- **FR-012**: Task queries, observations, pending changes, and sync metadata MUST be strictly scoped to an explicit `OwnerScope`; one partition's tasks or outbox items MUST NEVER appear in another partition's results.
- **FR-013**: Pre-sign-in / anonymous usage MUST be supported through a dedicated device-local partition (`OwnerScope.DeviceLocal`) isolated from all authenticated account partitions (`OwnerScope.Account`).
- **FR-014**: Mutations on `OwnerScope.DeviceLocal` tasks MUST NEVER generate remote synchronization outbox operations.
- **FR-015**: Signing in MUST NOT automatically claim, migrate, or transfer `OwnerScope.DeviceLocal` tasks into an authenticated account partition; device-local tasks remain available and isolated in `DeviceLocal` unless an explicit user-consented import flow is added in a later feature.
- **FR-016**: Logout and account switching MUST preserve each partition's tasks, tombstones, pending outbox operations, and sync metadata in place and MUST NEVER silently delete or reassign them.
- **FR-017**: Local persistence MUST enforce a safe retention and recovery policy: atomic write transactions (`withTransaction`), exported Room schemas (`exportSchema = true`), explicit tested schema migrations with destructive fallback migrations prohibited, and no automatic purge on account transitions.
- **FR-018**: Due dates MUST be represented, persisted, compared, and sorted as calendar dates (`YYYY-MM-DD`, date-only without timezone conversion), while `createdAt`, `updatedAt`, and `deletedAt` MUST be represented, persisted, and compared as UTC instants.

### Edge Cases

- Blank or whitespace-only title after trimming, leading/trailing whitespace normalization, very long text (120 / 2,000 boundaries and > boundaries), and multi-byte/surrogate-pair Unicode input (emojis, accented characters).
- Due dates around daylight-saving transitions and timezone offsets (calendar date `YYYY-MM-DD` must remain invariant).
- Equal sort values (same priority, same due date, same `createdAt`) and missing due dates (`null` always sorted last).
- Multiple offline edits followed by deletion, both for a previously synced task (`revision > 0`) and an unsynced task (`revision == 0` with `PENDING CREATE`).
- Simulated interruption / failed transaction mid-write (neither task nor outbox may be partially committed).
- A storage write fails after domain validation succeeds (mapped to domain persistence error without leaking `SQLiteException`).
- Switching between `DeviceLocal`, Account A, and Account B while task observation is active or with pending outbox operations present.

### Key Entities

- **OwnerScope**: Partition boundary separating `DeviceLocal` (anonymous/pre-sign-in local-only storage) from `Account(accountId)` (authenticated user-scoped storage).
- **Task**: User's task containing `id`, `ownerScope`, `title`, `description`, `priority`, `status`, `dueDate` (calendar date), `createdAt` (UTC instant), `updatedAt` (UTC instant), `deletedAt` (optional UTC instant tombstone), and `revision`.
- **PendingChange**: Durable, ordered outbox intent (`CREATE`, `UPDATE`, `DELETE`) with `operationId`, `ownerId`, `taskId`, `baseRevision`, `sequenceNumber`, snapshot fields, timestamps, attempt count, and status — recorded **only** for `OwnerScope.Account`.
- **SyncMetadata**: Per-account (`OwnerScope.Account`) synchronization progress state (`lastSuccessfulSyncAt`, `remoteCursor`, `updatedAt`) persisted for Feature 006 resumption.

## Success Criteria

### Measurable Outcomes

- **SC-001**: 100% of valid local task mutations are visible to reactive observers immediately while offline, with zero network dependency.
- **SC-002**: Closing and reopening persistent storage preserves every committed task, tombstone, pending outbox operation, and sync metadata record.
- **SC-003**: Every persisted mutation requiring synchronization (`OwnerScope.Account`) produces exactly one coalesced durable pending intent in deterministic order, while 100% of `OwnerScope.DeviceLocal` mutations produce zero outbox operations.
- **SC-004**: Invalid task inputs (blank title, over-length title/description, invalid raw values) return domain validation errors in 100% of cases without mutating prior saved tasks.
- **SC-005**: Search, status/priority filters, and all sort modes (`CREATED_AT`, `DUE_DATE`, `PRIORITY` in both directions) produce identical deterministic ordering across repeated queries with equal values and missing due dates.
- **SC-006**: Automated isolation tests across `DeviceLocal`, Account A, and Account B prove zero cross-partition data or outbox leakage, zero automatic anonymous-task transfer on sign-in, and zero data loss on account transitions.

## Assumptions

- Local persistence is implemented with Room (`androidx.room`) inside `:app`, keeping all Room entities, DAOs, and type converters strictly in the `data` layer; `domain` remains pure Kotlin using `java.time.LocalDate` (calendar date), `java.time.Instant` (UTC instant), and `AppOutcome`.
- Initial local revision for newly created tasks is `0L`; remote synchronization (Features 005–006) increments revisions upon remote acceptance.
- Search queries trim surrounding whitespace and match case-insensitively as a substring against `title` or `description` (`""` matches all non-deleted tasks).
- Description whitespace trimming trims leading/trailing whitespace and allows empty (`""`) descriptions.
- Explicit user-consented import/export of `DeviceLocal` tasks into an authenticated account is deferred to Feature 004; Feature 002 guarantees the partition separation and retention boundary that makes safe future import possible without data loss or accidental sync.

## Dependencies

- Depends on Feature 001 (`core/common/AppOutcome`, `core/dispatchers/DispatcherProvider`, Hilt setup).
- Unblocks Features 003–008.

## Explicit Exclusions

- Firebase or other remote task operations (Feature 005).
- Authentication UI, account creation, or explicit user-consented anonymous-task import UI (Feature 004).
- Background synchronization execution and conflict resolution UI (Features 006–007).
