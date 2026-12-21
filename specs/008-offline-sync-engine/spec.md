# Feature Specification: Offline Synchronization Engine

**Feature Branch**: `feature/008-offline-sync-engine`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Reliably transfer owner-scoped local task changes to and from the remote store while keeping local task data authoritative for the UI.

## Clarifications

### Session 2026-12-21

- Q: Which outbox records may be synchronized or retained across `DeviceLocal` and sign-out/account switches? -> A: Resolved from Features `002` and `006`: `OwnerScope.DeviceLocal` never generates outbox entries and never syncs; only the active authenticated `OwnerScope.Account(userId)` partition synchronizes remotely, and sign-out preserves each account's local tasks, tombstones, conflicts, and outbox in strict isolation.
- Q: For how long must local deleted-task tombstones be retained after remote synchronization? -> A: Retain local deleted-task tombstones permanently by default even after remote acknowledgement. Do not purge them automatically; active task queries continue filtering `deletedAt == null`. This guarantees zero task resurrection across arbitrary offline intervals, cursor resets, or later reconciliation.
- Q: Should users have a manual foreground sync trigger and `SyncStatusScreen`, and how must manual vs. background sync coordinate? -> A: Implement a functional `SyncStatusScreen` replacing `SyncStatusPlaceholderScreen` showing live states (`Synced`, `Pending`, `Syncing`, `Failed`, `Conflicted`, plus `Local only` when unauthenticated), pending and conflicted counts, last successful sync time, a manual `"Sync now"` CTA, loading/error/offline/empty states, and clear communication that WorkManager background sync is best-effort. Also expose live sync status in `Settings` and `Dashboard`. Manual `"Sync now"` and WorkManager background sync MUST share the same single-flight synchronization engine (`Mutex` + in-flight `Deferred` coalescing) so repeated taps or concurrent triggers never start simultaneous sync jobs.
- Q: What conflict-detection granularity and snapshot persistence belong in Feature 008 vs. Feature 009? -> A: Feature `008` performs task-level conflict detection for both remote push conflicts (`RemoteMutationOutcome.Conflict`) and overlapping remote pull changes (including remote tombstone deletions), persisting complete local and remote task snapshots (with remote tombstone state and revision metadata) durably in Room (`FieldOpsDatabase` v2). Feature `008` never overwrites unsynchronized local edits or silently merges fields; Feature `009` owns Conflict Resolution UI, field-level comparison, and user resolution choices.

## User Scenarios & Testing

### User Story 1 - Work offline and sync later (Priority: P1)

As a user, I can continue managing tasks without a connection, and pending changes are synchronized automatically in the background (best-effort) or via manual `"Sync now"` when connectivity returns.

**Why this priority**: Reliable offline-to-online synchronization is the product's defining capability.

**Independent Test**: Make local changes offline, restore connectivity, execute background or foreground sync, and verify remote and local committed state, revisions, and metadata.

**Acceptance Scenarios**:

1. **Given** the app is offline under an authenticated account, **When** I create, edit, or delete a task, **Then** the local change is immediately visible (or tombstoned for delete) and remains pending in the outbox while scheduling background sync.
2. **Given** connectivity and valid authentication return, **When** synchronization runs, **Then** successful pending changes are acknowledged, remote revisions update locally, and non-conflicting remote changes (including remote tombstones) appear locally without resurrecting deleted tasks.
3. **Given** a transient remote operation failure occurs, **When** synchronization ends, **Then** its pending intent remains available for retry with backoff while earlier successful operations in the batch stay acknowledged.

### User Story 2 - Recover safely from interruptions, duplicate work, and concurrent sync triggers (Priority: P1)

As a user, retries, process interruptions, or repeated `"Sync now"` taps concurrent with background workers never duplicate remote effects, launch simultaneous sync runs, or lose pending work.

**Why this priority**: Background execution and manual triggers can overlap or stop at any boundary.

**Independent Test**: Trigger concurrent `"Sync now"` and worker runs simultaneously, replay identical `operationId`s across crash/interruption boundaries, and verify single-flight execution, one logical remote result, and a recoverable outbox.

**Acceptance Scenarios**:

1. **Given** WorkManager is already running or `"Sync now"` is tapped multiple times rapidly, **When** multiple sync requests arrive concurrently for the same account, **Then** the shared sync engine executes only one active synchronization run and reuses/coalesces the in-flight operation cleanly.
2. **Given** the app stops after remote success (`operationId`) but before local acknowledgement, **When** synchronization retries, **Then** Feature `007`'s `operationId` idempotency prevents duplicate mutations or double revision increments and local outbox acknowledges cleanly.
3. **Given** a batch partially fails, **When** synchronization completes, **Then** successful operations are acknowledged, failed operations remain pending with incremented attempt counters, and local tasks remain consistent.

### User Story 3 - Inspect live sync status and preserve conflicts without silent overwrites (Priority: P2)

As a user, I can inspect live synchronization state across `SyncStatusScreen`, `Settings`, and `Dashboard`, trigger manual sync, and rely on both versions being preserved durably whenever a conflict occurs.

**Why this priority**: Users need transparent sync confidence and zero silent data loss when conflicts occur.

**Independent Test**: Drive every sync state (`Synced`, `Pending`, `Syncing`, `Failed`, `Conflicted`, `Local only`), push conflict, overlapping pull conflict (including remote tombstone deletion), and verify durable `ConflictSnapshot` persistence and live UI presentation.

**Acceptance Scenarios**:

1. **Given** an authenticated account has `0` vs. `N > 0` pending changes, active sync, failed sync, or `M > 0` conflicts, **When** I view `SyncStatusScreen`, `Settings`, or `Dashboard`, **Then** live state, pending count, conflicted count, last successful sync timestamp (never fabricated), and best-effort background sync guidance are displayed accurately.
2. **Given** a remote push returns `Conflict` OR a remote pull change arrives for a task with an unsynchronized pending local change (including a remote deletion tombstone), **When** synchronization processes it, **Then** both complete local and remote snapshots (including remote tombstone state and revision) are persisted durably in Room, the task is marked conflicted, and neither version is overwritten or silently merged.

## Requirements

### Functional Requirements

- **FR-001**: Local persistence (Room) MUST remain the single source of truth for all UI task reads.
- **FR-002**: The system MUST automatically schedule owner-scoped background synchronization (WorkManager with connected-network constraint and exponential backoff) whenever pending `OwnerScope.Account` work exists or an authenticated session activates, while `OwnerScope.DeviceLocal` MUST NEVER schedule or execute remote sync.
- **FR-003**: Synchronization MUST process durable pending operations in deterministic `sequenceNumber ASC` order strictly scoped to the active authenticated owner (`AccountIdentity.userId`).
- **FR-004**: A pending operation MUST be acknowledged (removed from `pending_changes`) only after its remote effect commits; failed operations MUST remain durable for retry.
- **FR-005**: Every outbox operation MUST reuse its stable `operationId` across retries so repeated or interrupted execution remains idempotent without duplicate effects or double revision increments.
- **FR-006**: Successful remote pull changes MUST be applied to Room transactionally without overwriting unsynchronized local edits (`PendingChange` or existing `ConflictSnapshot`).
- **FR-007**: The system MUST persist `SyncMetadata` (`remoteCursor`, `lastSuccessfulSyncAt`, `lastSyncStatus`, `lastSyncError`) across restarts and support full-snapshot reconciliation (`fetchAllTasks`) whenever `RemoteChangePage.requiresFullResync` is signaled.
- **FR-008**: The system MUST expose live sync state (`LOCAL_ONLY`, `SYNCED`, `PENDING`, `SYNCING`, `FAILED`, `CONFLICTED`), pending count, conflicted count, and last successful sync time across `SyncStatusScreen` (replacing `SyncStatusPlaceholderScreen`), `SettingsScreen`, and `DashboardScreen`.
- **FR-009**: Temporary network/service failures MUST schedule platform-appropriate retry with exponential backoff (`Result.retry()`), while authentication (`Unauthenticated`/`SessionExpired`) and permanent/unconfigured failures remain distinguishable without destructive data loss.
- **FR-010**: Partial batch failure MUST preserve acknowledged operations and remaining pending/failed operations atomically without corrupting local tasks.
- **FR-011**: Local deleted-task tombstones MUST be retained permanently by default (even after remote deletion acknowledgement) and MUST prevent stale remote records or full-snapshot reconciliations from resurrecting deleted tasks.
- **FR-012**: Both push `RemoteMutationOutcome.Conflict` and overlapping pull deltas (including remote tombstone deletions while a local edit/delete is pending) MUST trigger task-level conflict detection, persisting complete local and remote task snapshots (with remote tombstone state and revision) atomically in Room (`task_conflicts`, schema `v2` with explicit `MIGRATION_1_2` + migration test) without overwriting local changes or silently merging fields.
- **FR-013**: Synchronization MUST check active authenticated ownership before starting and at operation boundaries, stopping cleanly without writing or advancing cursors if the account signs out, expires, or switches.
- **FR-014**: Users MUST be able to trigger foreground sync via `"Sync now"` on `SyncStatusScreen`; manual `"Sync now"` and WorkManager background sync MUST share one single-flight sync coordinator so concurrent or rapid repeated triggers coalesce onto the single active run and never execute simultaneous sync operations.
- **FR-015**: All UI screens updated or added (`SyncStatusScreen`, `SettingsScreen`, `DashboardScreen`) MUST conform to Feature `004`–`005` Cobalt-Blue Material 3 design tokens, `AGENTS.md` §6 accessibility/edge-to-edge/adaptive rules, light/dark/large-font/expanded previews, and Navigation 3 (`SyncStatusKey`).

### Edge Cases

- Rapid repeated taps on `"Sync now"` or tapping `"Sync now"` while WorkManager `SyncWorker` is actively running.
- Process death or cancellation after remote `create`/`update`/`delete` succeeds but before local outbox acknowledgement or cursor save.
- Account sign-out, expiration (`SessionExpired`), or account switch while sync work is queued or mid-batch.
- Remote tombstone deletion arriving while a local edit is pending, or local tombstone waiting when a newer remote edit arrives.
- `RemoteChangePage.requiresFullResync == true` (recovery via paginated `fetchAllTasks` while preserving local pending edits and permanent tombstones).
- Unauthenticated (`DeviceLocal`), unconfigured (`FirebaseNotConfigured`), offline network failure, partial batch failure, and Room `v1 -> v2` database migration.

### Key Entities

- **SyncStateSummary**: Observable domain summary `{ status: SyncStatus, pendingCount: Int, conflictedCount: Int, lastSuccessfulSyncAt: Instant?, lastError: SyncError?, isBackgroundSyncBestEffort: Boolean }`.
- **ConflictSnapshot**: Durable domain/Room entity holding complete local `Task` snapshot, complete remote `RemoteTaskRecord` snapshot (including `deletedAt`, `revision`, `serverUpdatedAt`, `lastOperationId`), and `detectedAt` for Feature `009`.
- **SyncRunOutcome**: Result of a single-flight sync pass (`Succeeded`, `PartialFailure`, `NothingToSync`, `StoppedByAccountChange`, `Failed(error)`).

## Success Criteria

### Measurable Outcomes

- **SC-001**: Offline task mutations remain visible locally (`Pending`) until remote acknowledgement; synced state updates local revisions and clears acknowledged outbox entries.
- **SC-002**: Concurrent `"Sync now"` + WorkManager invocations coalesce into a single execution run (`activeExecutions == 1`), and replaying identical `operationId`s across simulated interruptions produces one logical remote effect.
- **SC-003**: Partial push/pull failures preserve committed acknowledgements and retryable failures independently without data corruption.
- **SC-004**: Permanent local tombstone tests and full-resync recovery tests confirm zero resurrection of deleted tasks across arbitrary offline intervals.
- **SC-005**: Push conflict and overlapping pull conflict tests (including remote tombstone deletions) persist complete local + remote snapshots in Room (`task_conflicts`) without overwriting pending local edits or silently merging fields.
- **SC-006**: Cross-account synchronization tests confirm `DeviceLocal` never syncs and account switch/sign-out/expiration stops active sync cleanly with zero cross-owner writes.
- **SC-007**: Room `v1 -> v2` migration test preserves all existing `tasks`, `pending_changes`, and `sync_metadata` rows while adding `task_conflicts` and sync status columns.
- **SC-008**: `SyncStatusScreen`, updated `SettingsScreen`, and updated `DashboardScreen` pass unit/ViewModel, instrumented Compose UI, and Navigation 3 tests across all sync states.

## Assumptions

- Features `002`, `006`, and `007` provide `TaskDao`, `PendingChangeDao`, `SyncMetadataDao`, `AuthRepository`, `OwnerScopeProvider`, and `TaskRemoteRepository`.
- Feature `009` owns Conflict Resolution UI, per-field diff presentation, and explicit resolution actions consuming `ConflictSnapshot` persisted by Feature `008`.
- `androidx.work:work-runtime-ktx` (`2.12.0`), `androidx.work:work-testing` (`2.12.0`), `androidx.hilt:hilt-work` (`1.4.0`), and `androidx.hilt:hilt-compiler` (`1.4.0`) are approved before modifying Gradle dependencies (`AGENTS.md` §4).

## Dependencies

- Depends on Features `002`, `006`, and `007`.
- Unblocks Feature `009` (Conflict resolution & reliability) and Feature `010`.

## Explicit Exclusions

- Conflict resolution UI, per-field diffs, or merge resolution actions (Feature `009`).
- Team synchronization or shared task ownership.
- Silent conflict resolution or last-write-wins overwrite.
- Guaranteed real-time push synchronization.
