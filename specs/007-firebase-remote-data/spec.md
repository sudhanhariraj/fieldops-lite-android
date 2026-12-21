# Feature Specification: Firebase Remote Data

**Feature Branch**: `feature/007-firebase-remote-data`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Add a secure, user-scoped remote task store and revision-aware operations that can report concurrent edits without overwriting data silently.

## Clarifications

### Session 2026-12-21

- Q: How should remote deletions and tombstone cleanup work? -> A: Represent remote deletions exclusively as tombstone documents (`deletedAt` set, `revision` incremented, `serverUpdatedAt` updated) and never hard-delete remote task documents from the Android client. Retain remote tombstones permanently by default (supporting arbitrary offline intervals with >=30 days minimum guarantee if optional server-side Firestore TTL cleanup is ever enabled later). Explicitly document and test a **Deletion-Recovery Strategy**: because a 30-day TTL alone cannot guarantee correctness if a device stays offline >30 days, Feature 007 retains tombstones indefinitely by default AND exposes paginated full-snapshot retrieval + cursor-staleness/recovery support so Feature 008 can reconcile safely without resurrecting deleted tasks if optional server TTL is enabled.
- Q: What scale, offline window, and change-feed cursor contract should be supported? -> A: Design for single-user scale (up to ~10,000 tasks per account) and arbitrary offline intervals using a paginated change feed ordered deterministically by `(serverUpdatedAt, taskId)` serialized into an opaque `String` cursor compatible with `SyncMetadata.remoteCursor`, guaranteeing zero skipped records sharing the same timestamp and no arbitrary offline expiration window.
- Q: Which Firebase configuration and emulator-test convention should be used? -> A: Follow Feature 006's repository-safe convention (`app/google-services.json` gitignored, safe `FirebaseNotConfigured` fallback when configuration is absent so builds, CI, unit tests, and UI tests run with zero secrets). Commit `firestore.rules`, `firestore.indexes.json`, `firebase.json`, and a Firebase Emulator security-rules & integration test suite documented in `quickstart.md` (runnable whenever Node.js/Firebase Emulator is available), paired with always-run JVM unit and contract tests in CI covering atomic revision checks, composite cursor pagination, tombstone propagation, error mapping, and ownership invariants.

## User Scenarios & Testing

### User Story 1 - Store and retrieve my remote tasks (Priority: P1)

As an authenticated user, my task changes can be stored remotely and retrieved under my account, including incremental changes across arbitrary offline intervals.

**Why this priority**: Remote task access and deterministic incremental retrieval are required before background synchronization can be built.

**Independent Test**: With an authenticated test identity, create, read, update, tombstone-delete, and paginate changes (including same-timestamp records) remotely, then verify subsequent requests return the committed task state and deterministic cursor progression.

**Acceptance Scenarios**:

1. **Given** an authenticated user, **When** a valid task is created remotely, **Then** it is stored under `users/{userId}/tasks/{taskId}` at initial remote `revision = 1` with `serverUpdatedAt` and `lastOperationId`.
2. **Given** tasks owned by the signed-in user (including deleted tombstones and multiple tasks sharing the same `serverUpdatedAt`), **When** changes are retrieved via paginated cursor queries, **Then** every modified or tombstoned task is returned deterministically in `(serverUpdatedAt, taskId)` order without skipping any same-timestamp record.
3. **Given** a task owned by another user, **When** the current user requests it, **Then** access is denied and no data is disclosed.

### User Story 2 - Detect concurrent edits and handle deletions safely (Priority: P1)

As a user, a concurrent remote edit or deletion conflict is reported so my local work is not silently overwritten, while retries of the same operation stay idempotent and remote deletions never hard-delete records.

**Why this priority**: Synchronization must preserve both versions when devices edit or delete the same task concurrently, and retries must never duplicate or misreport already-committed mutations.

**Independent Test**: Read a task at revision `N`, commit a competing update or tombstone deletion, then submit an update or delete based on `N` and verify a `Conflict` containing the current remote record is returned without modifying the remote document; verify retrying with the same `operationId` returns `Committed` idempotently.

**Acceptance Scenarios**:

1. **Given** the expected revision matches the remote revision, **When** I update or tombstone-delete a task, **Then** the remote task is updated atomically, its `deletedAt` (for delete) and `serverUpdatedAt` are updated, and its `revision` increments by `1`.
2. **Given** the expected revision is stale (and `operationId` differs), **When** I update or tombstone-delete a task, **Then** the mutation is rejected as a recognizable `Conflict` carrying the current remote task snapshot (including tombstone state if deleted) and the remote record remains unchanged.
3. **Given** a mutation (`create`, `update`, or `delete`) already succeeded remotely with `operationId`, **When** the same client retries with the same `operationId`, **Then** the operation returns idempotent `Committed` success with the already-committed remote record without incrementing `revision` again.

### User Story 3 - Enforce remote ownership and safe unconfigured fallback (Priority: P1)

As a user, remote access controls prevent anyone else from reading or changing my tasks, and the app operates safely even when Firebase configuration or network connectivity is unavailable.

**Why this priority**: Client behavior alone cannot protect personal task data, and local offline-first builds/CI must work without committed Firebase secrets.

**Independent Test**: Run security-rule tests with authenticated owner, different authenticated user, and unauthenticated identities (plus owner-mutation, hard-delete, and stale-revision rule checks), and verify missing `google-services.json` returns `FirebaseNotConfigured` cleanly.

**Acceptance Scenarios**:

1. **Given** no authenticated identity, **When** a task read or write is attempted, **Then** access is denied.
2. **Given** an authenticated identity, **When** it accesses another user's task path, attempts to mutate `ownerId`/`id`/`createdAt`, skips revision increment, or attempts a hard `delete`, **Then** access is denied.
3. **Given** Firebase configuration (`app/google-services.json`) is absent, **When** any remote task operation is invoked, **Then** the data source returns a structured `FirebaseNotConfigured` domain failure without throwing or crashing.

## Requirements

### Functional Requirements

- **FR-001**: Remote task records MUST be scoped beneath the authenticated owner's task collection at `users/{userId}/tasks/{taskId}` and MUST only execute for an authenticated owner (`OwnerScope.Account` / non-blank verified `userId`).
- **FR-002**: The remote service MUST support create, read-by-id, update, tombstone delete, paginated incremental change retrieval (`serverUpdatedAt` + `taskId` cursor), and paginated full-snapshot retrieval (for deletion recovery) needed by synchronization.
- **FR-003**: Remote task data MUST be mapped separately from domain task data; Firestore/Firebase types MUST NOT cross out of the data layer into `domain` or `presentation`.
- **FR-004**: Every remote task MUST have a positive integer revision (`>= 1`) starting at `1` on remote creation and incrementing by `1` on each accepted mutation.
- **FR-005**: An update or tombstone delete MUST validate the caller's expected base revision atomically with the write inside a Firestore transaction.
- **FR-006**: A matching revision MUST commit the update/tombstone and increment the revision by `1` while assigning a server timestamp (`serverUpdatedAt`).
- **FR-007**: A stale revision (with a different `operationId`) MUST return a recognizable `Conflict` containing the current remote task snapshot (including tombstone state) and MUST NOT overwrite the remote version.
- **FR-008**: Firestore Security Rules (`firestore.rules`) MUST require authentication and enforce owner-only read/write, immutable ownership (`ownerId`, `id`, `createdAt`), monotonic revision increment (`+1` on update, `1` on create), valid task field constraints, server-assigned `serverUpdatedAt == request.time`, and prohibition of client hard-deletes (`allow delete: if false`).
- **FR-009**: Remote errors MUST be mapped to stable domain outcomes (`AppOutcome`) without exposing Firebase/Firestore exception types outside the data layer.
- **FR-010**: Security rules and revision/cursor/tombstone behavior MUST have automated tests: committed Firestore Emulator security-rules & integration tests runnable when Firebase Emulator is available, plus always-run JVM unit and contract tests verifying atomic revision checks, composite cursor pagination, tombstone propagation, error mapping, and ownership invariants in CI.
- **FR-011**: Repository setup MUST NOT include `google-services.json`, private service-account credentials, or embedded secrets; when `FirebaseApp` is unconfigured, remote operations MUST return `FirebaseNotConfigured` safely without crashing.
- **FR-012**: Remote deletions MUST be represented exclusively as tombstone records (`deletedAt != null`, incremented `revision`, updated `serverUpdatedAt`, `lastOperationId`); the Android client MUST NEVER hard-delete remote documents. Remote tombstones MUST be retained permanently by default (and at least 30 days if an optional server-side TTL policy is configured later), with a documented and tested **Deletion-Recovery Strategy** (full-snapshot reconciliation + cursor-staleness signal) preventing deleted-task resurrection even if a device stays offline past an optional TTL window.
- **FR-013**: Incremental remote change retrieval MUST support single-user scale (up to ~10,000 tasks per account) and arbitrary offline intervals using a deterministic composite cursor `(serverUpdatedAt, taskId)` serialized as an opaque `String` compatible with `SyncMetadata.remoteCursor`, ensuring records with identical `serverUpdatedAt` timestamps are never skipped across pages.
- **FR-014**: Remote write operations (`create`, `update`, `delete`) MUST accept a caller-provided `operationId` stored as `lastOperationId`; retrying a write whose `operationId` matches the current remote record MUST return idempotent `Committed` success without double-incrementing `revision`, whereas a `create` on an existing `taskId` with a different `operationId` MUST return `Conflict`.

### Edge Cases

- Duplicate create request for an existing task ID (same `operationId` -> idempotent `Committed`; different `operationId` -> `Conflict`).
- Multiple tasks modified in the exact same millisecond/microsecond `serverUpdatedAt` across a page boundary.
- Update races with another update or with a tombstone deletion (`Conflict` carries remote tombstone record).
- Device offline longer than 30 days when optional server-side TTL is enabled vs. permanent tombstone retention (deletion-recovery via full-snapshot fetch + local tombstone preservation).
- Malformed or older remote document missing a required field or containing invalid enum/revision/timestamp values (mapped cleanly to `InvalidRemoteData` without crashing batch retrieval or mapped safely per contract).
- User attempts to mutate `ownerId`, `id`, or `createdAt`, or attempts a client hard-delete.
- Connectivity loss, permission denial, unauthenticated state, or missing `google-services.json` during read/write/transaction.
- Invalid or unparseable opaque `remoteCursor` passed to change feed (mapped cleanly to `InvalidCursor`).

### Key Entities

- **RemoteTaskRecord**: Owner-scoped domain snapshot of a remote task (`task`, `serverUpdatedAt`, `lastOperationId`) decoupled from Firestore DTOs.
- **RemoteTaskCursor**: Opaque `String` cursor encoding `(serverUpdatedAtEpochMs, serverUpdatedAtNanos, taskId)` (or structured domain wrapper with opaque string encoding) for deterministic paginated delta retrieval.
- **RemoteChangePage**: Paginated batch of `RemoteTaskRecord` entries (including tombstones), `nextCursor`, `hasMore`, and `recoveryRecommended` / watermark metadata.
- **RemoteMutationOutcome**: Sealed result of a remote write: `Committed(record)` vs. `Conflict(remoteRecord)` (plus `AppOutcome.Failure<RemoteTaskError>` for auth/network/validation/not-found/unconfigured errors).

## Success Criteria

### Measurable Outcomes

- **SC-001**: Authenticated create, read, update, tombstone-delete, and paginated composite-cursor change-feed tests return exact expected records and never skip same-timestamp tasks across page boundaries.
- **SC-002**: A stale-revision update or delete never mutates the remote record and returns `Conflict` with the current remote record in every race test; matching `operationId` retries return idempotent `Committed` without double-incrementing `revision`.
- **SC-003**: Security-rule tests deny unauthenticated access, cross-user reads/writes, `ownerId`/`id`/`createdAt` mutation, client hard-deletes, non-monotonic revision writes, and invalid field payloads.
- **SC-004**: Domain and presentation code compile with zero Firebase/Firestore imports, and `RemoteTaskError` leaks zero Firebase exception types.
- **SC-005**: Clean checkouts with no `google-services.json`, no Node.js, and no Firebase CLI build cleanly and pass all JVM unit/contract tests, lint, formatting, and instrumented UI tests with `FirebaseNotConfigured` fallback verified.
- **SC-006**: The deletion-recovery strategy (permanent tombstones default + full-snapshot reconciliation fallback for optional >=30-day TTL) is documented and covered by automated tests proving zero deleted-task resurrection.

## Assumptions

- Firebase Authentication supplies the stable owner ID (`AccountIdentity.userId` / `OwnerScope.Account.accountId`) defined by Feature `006`.
- Cloud Firestore (`com.google.firebase:firebase-firestore` under existing `firebase-bom:35.3.0`) is the remote backend, kept strictly behind a `TaskRemoteDataSource` interface in `feature/task/data/` (or `feature/sync/data/`—placed cleanly in `feature/task/` remote data & domain interfaces so Feature `008` consumes it directly without cross-feature presentation/data coupling).
- Feature `002` defines canonical `Task` fields, validation constraints, `OwnerScope`, and `SyncMetadata.remoteCursor: String?`.
- `com.google.gms.google-services` remains unapplied in the repository until a developer supplies a gitignored `app/google-services.json` locally; when `google-services.json` is absent, `FirebaseApp.getApps(context)` is empty and `FirestoreTaskRemoteDataSource` returns `RemoteTaskError.FirebaseNotConfigured` safely.

## Dependencies

- Depends on Features `002` and `006`.
- Unblocks Feature `008` (Offline synchronization engine).

## Explicit Exclusions

- WorkManager scheduling, outbox draining, or synchronization orchestration (Feature `008`).
- Conflict-resolution UI or automatic field-merge policy (Feature `009`).
- Team access, sharing, analytics, and remote account administration.
