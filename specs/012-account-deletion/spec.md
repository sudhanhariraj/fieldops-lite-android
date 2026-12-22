# Feature Specification: Account Deletion and Remote Data Erasure

**Feature Branch**: `feature/012-account-deletion`
**Created**: 2026-12-22
**Status**: Clarified
**Input**: Implement the deferred account deletion workflow (referenced in Features 006 and 010) allowing authenticated users to permanently delete their cloud account and all remote and local account-scoped data while preserving DeviceLocal and other accounts' partitions.

## Clarifications

### Session 2026-12-22

- Q: How should re-authentication and confirmation UX work for account deletion? -> A: Require explicit irreversible confirmation inside an account-deletion dialog displaying exact unsynchronized pending-change and unresolved-conflict counts (`> 0`), and collect the user's current password directly inside the confirmation dialog to re-authenticate upfront before erasing any remote or local data (`InvalidCredentials` aborts safely with zero side effects, preventing stale-credential `RequiresRecentLogin` failures mid-deletion).
- Q: How should remote Firestore erasure work with Feature 007's tombstone rules and partial network failures? -> A: Preserve `allow delete: if false` on normal task operations while adding an explicit owner-gated `/users/{userId}` `accountDeletionPending: true` state in `firestore.rules` allowing the verified owner to batch-delete all `/users/{userId}/tasks/*` documents and the `/users/{userId}` marker during account deletion before revoking Firebase Auth (`user.delete()`). If connectivity drops mid-erasure, abort safely without deleting Firebase Auth or clearing the local partition so retry completes cleanly; only after remote erasure and auth deletion succeed does an atomic Room transaction purge `tasks`, `pending_changes`, `sync_metadata`, and `task_conflicts` exclusively for the deleted account (`DeviceLocal` and other accounts remain untouched).

## User Scenarios & Testing

### User Story 1 - Permanently delete an authenticated account and its remote data (Priority: P1)

As an authenticated user, I can permanently delete my account from the Account screen after receiving a clear irreversible warning, so my credentials and cloud-stored tasks and tombstones are erased permanently.

**Why this priority**: Account deletion was explicitly deferred in Feature `006` until remote synchronization and deletion semantics stabilized; it is also a standard store/privacy requirement when account creation is offered.

**Independent Test**: Exercise account deletion against fake/emulator auth and remote stores across normal completion, pending unsynchronized local changes warning, stale-credential re-authentication (`requires-recent-login`), and missing remote configuration states.

**Acceptance Scenarios**:

1. **Given** an authenticated user requests account deletion while online, **When** they review the irreversible impact warning (including the exact count of unsynchronized pending local changes, if any) and confirm, **Then** all remote account task/tombstone documents are erased, the auth account is deleted, and the active scope transitions safely to signed-out `DeviceLocal`.
2. **Given** the user's authentication session is too old for sensitive deletion operations, **When** deletion requires recent authentication, **Then** the user is prompted to re-authenticate cleanly before deletion proceeds rather than failing with raw provider errors.

---

### User Story 2 - Clean up only the deleted account's local partition while preserving isolation (Priority: P1)

As a shared-device user, deleting Account A removes Account A's local tasks, tombstones, pending outbox entries, conflict snapshots, and sync cursor completely, without altering `DeviceLocal` or any other cached account partition (`Account B`).

**Why this priority**: Strict cross-account and `DeviceLocal` ownership isolation from Feature `002` and Feature `006` must never be violated during destructive cleanup.

**Independent Test**: Seed tasks, conflicts, sync metadata, and outbox rows for `DeviceLocal`, Account A, and Account B; delete Account A and assert Account A's rows/jobs are completely removed while `DeviceLocal` and Account B remain intact.

**Acceptance Scenarios**:

1. **Given** `DeviceLocal`, Account A, and Account B each have persisted tasks, conflicts, and outbox operations, **When** Account A completes deletion, **Then** zero rows remain for Account A, pending sync work for Account A is cancelled, and `DeviceLocal` and Account B data remain untouched.

---

### User Story 3 - Safe handling when offline or unconfigured (Priority: P2)

As a field user, if I am offline or the backend is not configured when attempting account deletion, the app blocks destructive partial local deletion and explains clearly that network connectivity (or backend configuration) is required.

**Why this priority**: Deleting local state while leaving the cloud account active—or failing silently—creates inconsistent ownership and data loss surprises.

**Independent Test**: Trigger account deletion offline and in unconfigured mode; verify local partition remains intact and actionable error messaging is displayed.

**Acceptance Scenarios**:

1. **Given** the device is offline or backend services are unavailable, **When** the user selects Delete Account, **Then** remote/account deletion is not executed locally in half-deleted state and a clear retryable message is shown.

### Edge Cases

- User cancels deletion on the confirmation or re-authentication prompt (no local or remote changes occur).
- Active background synchronization worker is running when deletion begins (must be coordinated/cancelled cleanly).
- Remote account has thousands of tasks + tombstones requiring paginated batch deletion before auth revocation.

## Requirements

### Functional Requirements

- **FR-001**: System MUST provide an explicit account deletion flow accessible from Account settings only while authenticated (`OwnerScope.Account`).
- **FR-002**: Deletion confirmation MUST warn clearly that action is irreversible, surface any unsynchronized pending local change or unresolved conflict counts, and require current-password entry for upfront re-authentication.
- **FR-003**: System MUST cancel pending sync work for the account, erase remote user-owned data cleanly (via explicit deletion-pending Firestore rules and batched deletion), delete the authentication account, and purge only that account's local partition atomically.
- **FR-004**: System MUST verify re-authentication upfront and surface `InvalidCredentials`, `RequiresRecentLogin`, and network errors cleanly without leaving half-deleted local state.
- **FR-005**: Account deletion MUST NEVER read, modify, or delete `OwnerScope.DeviceLocal` data or any other account's local partition.
- **FR-006**: Account deletion MUST refuse partial execution when offline (upon network failure) or when backend configuration is absent (`FirebaseNotConfigured`), preserving local data until deletion succeeds remotely.

## Success Criteria

- **SC-001**: Deleted account has zero remaining remote documents and zero local tasks, tombstones, outbox items, conflict records, or sync metadata.
- **SC-002**: `DeviceLocal` and secondary cached account partitions retain 100% of their records after another account's deletion.
- **SC-003**: Pending-change warning, stale-credential re-authentication, offline guard, and missing-config fallback are covered by automated unit and UI tests.

## Dependencies

- Depends on Features `006`, `007`, `008`, `009`, and `010`.

## Assumptions

- Sign-out continues to retain local account partitions untouched (`Feature 006`); only explicit Account Deletion purges data.
