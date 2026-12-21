# Research: Feature 007 — Firebase Remote Data

## Decision 1: Official Firebase Cloud Firestore Dependency Under Existing BoM
- **Decision**: Add the main non-`-ktx` official module `com.google.firebase:firebase-firestore` mapped through the existing approved `com.google.firebase:firebase-bom:35.3.0` (`firebase-firestore` `27.3.0` per official [Firebase Android SDK Release Notes](https://firebase.google.com/support/release-notes/android)). Continue using `kotlinx-coroutines-play-services:1.11.0` (already in `gradle/libs.versions.toml`) for `.await()` on Firestore `Task`s, and keep `com.google.gms.google-services` unapplied so builds/CI succeed without `app/google-services.json`.
- **Rationale**: Satisfies `AGENTS.md` §4 (official stable versions, no `-ktx`), `AGENTS.md` §8 (`.await()`), and Feature `006` / `FR-011` (`FirebaseApp.getApps(context)` check -> `RemoteTaskError.FirebaseNotConfigured` when unconfigured).
- **Note for user approval (`AGENTS.md` §4)**: Adding `firebase-firestore` to `gradle/libs.versions.toml` and `app/build.gradle.kts` introduces a new library artifact (using the already-approved `firebase-bom = "35.3.0"`) and will be confirmed before implementation begins.

## Decision 2: Deterministic Composite Cursor (`(serverUpdatedAt, taskId)`)
- **Decision**: Every remote task document stores a Firestore server-assigned timestamp (`serverUpdatedAt = FieldValue.serverTimestamp()`, validated in `firestore.rules` as `request.resource.data.serverUpdatedAt == request.time`) plus string field `id == taskId`. Change-feed queries run:
  `collection("users/{userId}/tasks").orderBy("serverUpdatedAt", ASC).orderBy("id", ASC).limit(pageSize)`
  and, when a cursor is provided, `.startAfter(Timestamp(seconds, nanoseconds), lastTaskId)`.
  Encode the cursor into `SyncMetadata.remoteCursor`-compatible opaque `String` (e.g., `"v1:<seconds>:<nanos>:<base64UrlTaskId>"`) so arbitrary `taskId` strings and exact nanosecond precision round-trip losslessly.
- **Rationale**: Pure timestamp cursors (`whereGreaterThan("serverUpdatedAt", ts)` or `startAfter(ts)`) skip documents sharing the exact same timestamp across a page boundary. Ordering by `(serverUpdatedAt, id)` with `startAfter(ts, id)` guarantees total ordering across single-user scale (~10,000 tasks) and arbitrary offline durations. Paired with a committed `firestore.indexes.json` single-collection composite index (`serverUpdatedAt` ASC, `id` ASC).

## Decision 3: Tombstone Retention & Deletion-Recovery Strategy (Addressing >30-Day Offline Conflict)
- **Decision**:
  1. **Default behavior**: Client deletes NEVER call Firestore `.delete()`. Instead, `deleteTask(...)` executes a Firestore transaction setting `deletedAt` (client UTC timestamp), `updatedAt`, `serverUpdatedAt = request.time`, `lastOperationId`, and `revision = currentRevision + 1`. Remote tombstones are **retained permanently by default** (no automatic client purge, no default Firestore TTL policy deployed).
  2. **Why permanent default + recovery contract**: A 30-day TTL alone cannot guarantee correctness if a device stays offline >30 days (a purged tombstone would never appear in delta queries after day 30, causing a previously cached local task or stale edit to resurrect or linger).
  3. **Recovery contract for optional >=30-day TTL**: Feature `007` ALSO exposes `fetchAllTasks(ownerId, pageSize, pageCursor)` (full active + tombstone snapshot paginated by `id`) AND `RemoteChangePage.requiresFullResync` / `RemoteTaskError.CursorStale` metadata support (plus `oldestRetainedTombstoneAt` / configurable retention threshold check) so if a deployment ever enables server-side Firestore TTL (>=30 days), Feature `008` can detect an expired delta cursor and fall back to full-snapshot reconciliation where missing non-pending local synced tasks are safely tombstoned locally instead of resurrected.
- **Rationale**: Satisfies both permanent correctness by default and a safe, tested recovery path if operational retention limits are introduced later.

## Decision 4: Atomic Revision Check & `operationId` Idempotency
- **Decision**: All remote mutations (`createTask`, `updateTask`, `deleteTask`) execute inside `FirebaseFirestore.runTransaction { ... }`:
  - `createTask`: Reads doc. Missing -> writes doc with `revision = 1L`, `lastOperationId = request.operationId`, `serverUpdatedAt = FieldValue.serverTimestamp()`. Exists with `lastOperationId == request.operationId` -> returns `Committed` idempotently (re-reading exact committed server timestamp/record). Exists with different `lastOperationId` -> returns `Conflict(existingRecord)`.
  - `updateTask` / `deleteTask`: Reads doc. Missing -> returns `AppOutcome.Failure(RemoteTaskError.NotFound)`. Exists with `lastOperationId == request.operationId` -> returns `Committed(existingRecord)` idempotently. Exists with `revision != expectedRevision` -> returns `Conflict(existingRecord)` without writing. Exists with `revision == expectedRevision` -> writes updated fields (or `deletedAt` tombstone for delete) with `revision = expectedRevision + 1L`, `lastOperationId = request.operationId`, `serverUpdatedAt = FieldValue.serverTimestamp()`, then reads committed snapshot (or resolves server timestamp cleanly) to return `Committed(updatedRecord)`.
- **Note on Firestore `runTransaction` + `serverTimestamp()`**: Inside a Firestore transaction, the server timestamp is materialized upon commit; re-reading `docRef.get().await()` immediately after `runTransaction` resolves (or reading the committed snapshot via `Source.SERVER`) returns the exact server-assigned `serverUpdatedAt` timestamp! If the immediate post-commit read fails transiently while the transaction already committed, a retry with the same `operationId` hits the idempotency branch and returns the exact committed record cleanly!

## Decision 5: Package Placement & Clean Architecture Boundaries
- **Decision**: Place remote contracts and implementation cleanly inside `feature/task/` (`domain/model/RemoteTask*.kt`, `domain/repository/TaskRemoteRepository.kt`, `data/remote/{TaskRemoteDataSource, FirestoreTaskRemoteDataSource, RemoteTaskMapper, RemoteTaskErrorMapper}.kt`, `di/TaskRemoteModule.kt`) — OR wait: let's keep `feature/task/` as the task domain/data home (just like `TaskRepository` and `TaskOutboxRepository` live in `feature/task/`), so `feature/sync/` in Feature `008` simply injects `TaskRemoteRepository` and `TaskOutboxRepository` from `feature/task/domain/` without violating `AGENTS.md` §5 (features never import another feature's `data`).
- **Rationale**: Zero cross-feature `data` coupling, zero new Gradle modules, strictly adheres to `presentation -> domain <- data`.

## Decision 6: Security Rules & Repository-Safe Testing
- **Decision**:
  - Commit `firestore.rules`, `firestore.indexes.json`, `firebase.json` (emulator configuration only; zero project IDs or secrets), and `tests/firestore-rules/` (`package.json` + `@firebase/rules-unit-testing` test suite) with step-by-step instructions in `quickstart.md`.
  - Because Node.js and Firebase CLI are absent locally and in `.github/workflows/android-ci.yml`, `tests/firestore-rules/` runs conditionally whenever Node/Firebase Emulator is installed, while **always-run JVM unit & contract tests** in `app/src/test/` verify:
    1. Pure-Kotlin cursor codec & composite `(serverUpdatedAt, taskId)` pagination with identical timestamps.
    2. Atomic revision checks, `Conflict` preservation, tombstone non-hard-delete, and `operationId` idempotency against a stateful `InMemoryRemoteTaskStore` + `FakeTaskRemoteDataSource` mirroring the exact `firestore.rules` + transaction invariants.
    3. `RemoteTaskErrorMapper`, `RemoteTaskDtoMapper`, and `FirebaseNotConfigured` fallback behavior.
    4. Deletion-recovery contract tests (>30-day offline cursor vs. permanent tombstone & full-snapshot recovery).
- **Rationale**: Satisfies `FR-010`, `FR-011`, and `SC-005` cleanly without breaking builds or existing CI.
