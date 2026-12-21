# Feature Specification: Conflict Resolution and Reliability

**Feature Branch**: `feature/009-conflict-resolution-reliability`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Let users inspect and explicitly resolve task conflicts while hardening retries, deletion, and account lifecycle edge cases.

## Clarifications

### Session 2026-12-21

- Q: Which task fields count as conflicting, and should non-overlapping local/remote edits be merged automatically or always sent to the user? -> A: Compare all five user-editable task fields (`title`, `description`, `priority`, `status`, `dueDate`) plus deletion state (`deletedAt != null`). Display differing fields explicitly in the conflict comparison UI alongside timestamps and revision metadata for context. Always present detected task-level conflicts to the user for an explicit resolution decision; never silently auto-merge non-overlapping field changes.
- Q: Which fields can users edit during manual resolution, and should the resolution be saved immediately or queued offline-first for synchronization? -> A: Allow editing all five user-editable task fields (`title`, `description`, `priority`, `status`, `dueDate`) during manual conflict review. Support **Keep local**, **Accept remote**, and **Manual resolve**. **Keep local** and **Manual resolve** MUST execute as atomic Room transactions updating `tasks`, clearing the conflict row, and creating a `PENDING` outbox `UPDATE` operation anchored to `remoteRecord.task.revision` (then scheduling WorkManager sync). **Accept remote** applies the remote task snapshot and revision directly to Room and clears the conflict + stale outbox entry without queuing a push. Conflict inspection and resolution MUST work offline. If a newer remote revision arrives before the resolution syncs, the revision mismatch MUST produce a new conflict rather than overwriting remote changes.
- Q: If a remote task is deleted (`deletedAt != null`) while local edits exist, which explicit resolution choices should be offered? -> A: Offer **Accept deletion** (apply the remote tombstone to the original task ID and clear the conflict) and **Save as new task** (keep the original task ID permanently tombstoned in Room and generate a genuinely new task ID with reset creation/update timestamps and a fresh outbox `CREATE` operation from the local or manually edited field values). Never un-tombstone or restore the original remote task ID.

## User Scenarios & Testing

### User Story 1 - Understand a conflict (Priority: P1)

As a user, I can open any conflicted task from Synchronization Status or Task Details, compare local and remote versions side-by-side, and understand exactly which fields and deletion states changed.

**Why this priority**: Users need complete, accurate context to make an informed resolution choice without losing work.

**Independent Test**: Seed different local and remote versions (including remote deletion tombstones) and verify the conflict view highlights every differing field among `title`, `description`, `priority`, `status`, `dueDate`, and deletion state, plus timestamps and revision metadata.

**Acceptance Scenarios**:

1. **Given** a task is conflicted, **When** I open its conflict view from `SyncStatusScreen` or `TaskDetailScreen`, **Then** I see both local and remote snapshots, every differing field highlighted explicitly, and revision/timestamp context.
2. **Given** a task is not conflicted, **When** I open task details, **Then** conflict resolution actions are not shown.

### User Story 2 - Choose how to resolve offline-first (Priority: P1)

As a user, I can explicitly keep local, accept remote, or manually edit and save a resolution (or accept deletion / save as a new task when the remote task was deleted) offline or online.

**Why this priority**: No version or user edit should ever be discarded or overwritten without deliberate user choice.

**Independent Test**: Exercise Keep local, Accept remote, Manual resolve, Accept deletion, and Save as new task while offline and online; verify atomic Room state, `remoteRecord.task.revision` anchoring, new task ID + `CREATE` outbox for Save as new task, and re-conflict when remote advances again.

**Acceptance Scenarios**:

1. **Given** an active two-way conflict (`deletedAt == null` on both), **When** I choose **Keep local** or **Manual resolve**, **Then** Room atomically updates the task, clears the conflict, and queues an outbox `UPDATE` anchored to `remoteRecord.task.revision` while scheduling WorkManager sync—even while offline.
2. **Given** an active conflict, **When** I choose **Accept remote**, **Then** Room atomically applies `remoteRecord.task` (including revision) and clears the conflict and stale outbox entry without queuing a push.
3. **Given** a remote tombstone conflict (`remoteRecord.task.deletedAt != null`), **When** I choose **Accept deletion**, **Then** the original task ID becomes a permanent local tombstone and the conflict clears; **When** I choose **Save as new task**, **Then** the original task ID remains permanently tombstoned and a new task with a fresh ID, reset timestamps, `revision = 0`, and a new outbox `CREATE` operation is persisted atomically.
4. **Given** a local-delete vs. remote-edit conflict (`localTask.deletedAt != null`, `remoteRecord.task.deletedAt == null`), **When** I choose **Keep local deletion**, **Then** deletion policy wins via an outbox `DELETE` anchored to `remoteRecord.task.revision`, or I can explicitly choose **Accept remote** to retain the remote edit.

### User Story 3 - Recover from lifecycle edge cases (Priority: P2)

As a user, repeated edits, failures, deletion while updates are pending, account changes, logout, session expiration, and app termination never corrupt task ownership, conflict snapshots, or outbox consistency.

**Why this priority**: Real-world mobile reliability depends on safe behavior under interruptions, retries, and account switches.

**Independent Test**: Simulate failed pushes followed by edits/deletions, logout/account switches mid-sync or during conflict review, and app restarts across unresolved/resolved conflicts; verify zero cross-account leakage and unambiguous recoverable state.

**Acceptance Scenarios**:

1. **Given** logout, session expiration, or account switch while viewing or resolving a conflict or during sync, **When** the transition completes, **Then** no resolution or mutation writes under another account and each account's conflicts and outbox remain strictly isolated.
2. **Given** a task has a `PENDING` or `FAILED` outbox update and the user deletes it locally, **When** deletion commits and sync resumes, **Then** the deletion policy coalesces cleanly without leaving an orphaned update or resurrecting stale content.
3. **Given** app termination before or after saving a resolution, **When** the app restarts, **Then** unresolved conflicts remain intact with both snapshots or committed resolutions persist durably in Room ready for sync.

### User Story 4 - Navigate and verify synchronization state seamlessly (Priority: P2)

As a user, I can see conflicted items from Synchronization Status and Task Details, distinguish synced, pending, synchronizing, failed, and conflicted work accurately, and return cleanly without resolving when undecided.

**Why this priority**: Users must never feel trapped in conflict resolution or misled about best-effort background sync.

**Independent Test**: Drive all sync states and verify `SyncStatusScreen` lists conflicted items with navigation into `ConflictResolutionScreen`, `TaskDetailScreen` surfaces conflict state with a direct resolution link, and Back navigation preserves unresolved conflicts intact.

**Acceptance Scenarios**:

1. **Given** an account has unresolved conflicts, **When** I open `SyncStatusScreen` or a conflicted task's `TaskDetailScreen`, **Then** conflicted tasks are clearly surfaced with direct access to inspect and resolve each conflict.
2. **Given** I open `ConflictResolutionScreen` and press Back or Cancel without choosing an action, **When** I return, **Then** the conflict and both snapshots remain untouched and unresolved.

## Requirements

### Functional Requirements

- **FR-001**: Conflict inspection MUST compare all five user-editable fields (`title`, `description`, `priority`, `status`, `dueDate`) plus deletion state (`deletedAt != null`), highlight differing fields explicitly, and display local and remote timestamps and revision metadata without silently auto-merging non-overlapping fields.
- **FR-002**: Conflict resolution MUST present explicit actions matching the conflict shape: for active two-way conflicts, **Keep local**, **Accept remote**, and **Manual resolve** (editing all five fields with validation); for remote-tombstone conflicts, **Accept deletion** and **Save as new task**; for local-tombstone vs. remote-edit conflicts, **Keep local deletion** and **Accept remote**.
- **FR-003**: **Keep local**, **Manual resolve**, and **Keep local deletion** MUST execute as atomic Room transactions updating `tasks`, clearing `task_conflicts` (and stale outbox rows), and queuing a new `PENDING` outbox operation (`UPDATE` or `DELETE`) anchored to `remoteRecord.task.revision` (then scheduling WorkManager sync). Any newer remote revision arriving before push MUST produce a new conflict rather than overwriting remote data.
- **FR-004**: **Save as new task** MUST preserve the original task ID as a permanent local tombstone (`remoteRecord.task`) and atomically insert a newly generated task ID (`idGenerator.newId()`, fresh `createdAt`/`updatedAt = now`, `revision = 0`, `deletedAt = null`) plus a fresh outbox `CREATE` operation (scheduling WorkManager sync), never un-tombstoning the original ID.
- **FR-005**: Conflict inspection and all resolution actions MUST work offline in Room without requiring network connectivity; **Accept remote** and **Accept deletion** MUST apply the remote snapshot directly without queuing a push, while keeping unresolved snapshots intact if the user navigates back without resolving.
- **FR-006**: `SyncStatusScreen` MUST list unresolved conflicts (navigable to `ConflictResolutionKey(taskId)`) while retaining honest best-effort WorkManager messaging and live sync state/timestamps; `TaskDetailScreen` MUST surface a clear conflict indicator and direct `"Resolve conflict"` action when the opened task is conflicted (and block conflicting silent status/edit overwrites while conflicted).
- **FR-007**: Outbox and conflict lifecycle hardening MUST ensure that editing or deleting a task with `PENDING` or `FAILED` outbox entries coalesces cleanly (no duplicate pending entries or stale updates pushing after deletion), deleting a task during conflict clears or resolves safely per deletion policy, and `TaskSyncEngine` / `ConflictResolutionRepository` handle mid-action sign-out, expiration, missing/already-resolved conflicts, and process death cleanly.
- **FR-008**: Every conflict read, diff calculation, and resolution transaction MUST enforce active `OwnerScope.Account(userId)` matching `conflict.ownerScope`, preventing cross-account reads, writes, or background sync execution during logout, switching, retry, or process recovery.
- **FR-009**: Conflict comparison, resolution transactions, revision-mismatch re-conflict behavior, permanent tombstone preservation (`Save as new task` fresh ID + `CREATE`), lifecycle edge cases, ViewModels, Navigation 3 routes, and UI states MUST be verified by automated domain, data, presentation, and Compose UI / instrumented tests tagged with `FR-xxx` / `USx`.
- **FR-010**: Conflict UI (`ConflictResolutionScreen` and updated `SyncStatusScreen` / `TaskDetailScreen` conflict surfaces) MUST follow Feature `004`–`005` Cobalt-Blue Material 3 design tokens, `AGENTS.md` §6 accessibility (`>= 48dp` touch targets, content descriptions), adaptive layouts, font scaling, light/dark/large-font/expanded previews, and Navigation 3 (`ConflictResolutionKey(taskId)`).

### Edge Cases

- Newer remote revision commits on the server while the user is reviewing a conflict or before a saved resolution pushes (`baseRevision == stale` triggers re-conflict instead of overwrite).
- User navigates back or closes app mid-review without confirming a resolution (conflict snapshots preserved unchanged).
- User double-taps a resolution button or resolves a conflict that was already resolved concurrently (single-flight guard / clean not-found recovery without duplicate tasks or crashes).
- Remote deletion (`deletedAt != null`) vs. local edit: original ID stays permanently tombstoned on **Save as new task** while generating a brand-new ID + `CREATE` outbox entry.
- Deleting or editing a task whose outbox entry previously entered `FAILED` state (must supersede `FAILED` entry cleanly so stale updates do not race with deletion).
- Account sign-out, session expiration, or account switch while viewing or saving a conflict.
- Validation failure during Manual resolve (empty title, invalid state, etc. blocks save with clear inline error while keeping conflict intact).

### Key Entities

- **ConflictDiff**: Pure-Kotlin comparison model listing differing fields (`ConflictField`: `TITLE`, `DESCRIPTION`, `PRIORITY`, `STATUS`, `DUE_DATE`, `DELETION_STATE`) and deletion posture (`ACTIVE_BOTH`, `REMOTE_DELETED`, `LOCAL_DELETED`, `BOTH_DELETED`) built from `ConflictSnapshot`.
- **ConflictResolutionChoice**: Explicit sealed user decision (`KeepLocal`, `AcceptRemote`, `ManualResolve(draft: TaskDraft)`, `AcceptDeletion`, `SaveAsNewTask(draft: TaskDraft)`, `KeepLocalDeletion`).
- **ConflictResolutionResult**: Outcome of persisting a resolution (`Resolved(taskId: String, createdTaskId: String?)`).

## Success Criteria

### Measurable Outcomes

- **SC-001**: Users can inspect all 5 editable fields, deletion state, highlighted differences, and local/remote revisions & timestamps before choosing any action.
- **SC-002**: Every resolution choice executes atomically in Room, works completely offline, survives process restart, and leaves zero partial or orphaned outbox/conflict rows.
- **SC-003**: A newer remote revision arriving before push causes **Keep local** / **Manual resolve** to trigger a fresh `ConflictSnapshot` rather than overwriting remote data.
- **SC-004**: **Save as new task** keeps the original task ID permanently tombstoned and inserts a distinct new task ID with `revision = 0` and an outbox `CREATE`.
- **SC-005**: Lifecycle hardening tests confirm owner isolation (`OwnerScope.Account`), clean handling of `FAILED` -> `DELETE` coalescing, Back without resolve, validation errors, and Navigation 3 / Compose UI parity across all states.

## Assumptions

- Feature `008` already persists complete `ConflictSnapshot` rows in Room (`task_conflicts`) and drives live `SyncStatusScreen`, `SettingsScreen`, and `DashboardScreen` states (`LOCAL_ONLY`, `SYNCED`, `PENDING`, `SYNCING`, `FAILED`, `CONFLICTED`) with honest best-effort WorkManager copy.
- Feature `007`'s Firestore transaction `expectedRevision` check rejects stale `UPDATE`/`DELETE` pushes when `remoteRevision > baseRevision` and returns `RemoteMutationOutcome.Conflict(remoteRecord)`.
- No new Gradle dependencies are needed for Feature `009`.

## Dependencies

- Depends on Features `002`, `006`, `007`, and `008`.
- Unblocks final release hardening and audit in Feature `010`.

## Explicit Exclusions

- Automatic last-write-wins or silent non-overlapping field auto-merge.
- Collaborative multi-user editing or comments.
- Guaranteed immediate background synchronization.
