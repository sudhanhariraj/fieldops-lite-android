# Feature Specification: Account Deletion and Remote Data Erasure

**Feature Branch**: `feature/012-account-deletion`
**Created**: 2026-12-22
**Status**: Draft
**Input**: Implement the deferred account deletion workflow (referenced in Features 006 and 010) allowing authenticated users to permanently delete their cloud account and all remote and local account-scoped data while preserving DeviceLocal and other accounts' partitions.

## Clarifications Needed

- **Re-authentication & Confirmation UX** `[NEEDS CLARIFICATION]`: Should account deletion require re-entering the account password (or recent-session verification) and typing a confirmation keyword before executing deletion?
- **Partial Network Failure Handling** `[NEEDS CLARIFICATION]`: If connectivity drops after erasing some remote task documents but before deleting the auth identity, should a retriable deletion state block re-syncing stale writes and prompt retry?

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
- **FR-002**: Deletion confirmation MUST warn clearly that action is irreversible and surface any unsynchronized pending local change or unresolved conflict counts.
- **FR-003**: System MUST cancel pending sync work for the account, erase remote user-owned data cleanly (with security rules / batched deletion support), delete the authentication account, and purge only that account's local partition atomically.
- **FR-004**: System MUST handle recent-login requirements by prompting re-authentication rather than surfacing raw exceptions or leaving half-deleted state.
- **FR-005**: Account deletion MUST NEVER read, modify, or delete `OwnerScope.DeviceLocal` data or any other account's local partition.
- **FR-006**: Account deletion MUST refuse partial execution offline or when backend configuration is absent, preserving local data until deletion can succeed remotely.

## Success Criteria

- **SC-001**: Deleted account has zero remaining remote documents and zero local tasks, tombstones, outbox items, conflict records, or sync metadata.
- **SC-002**: `DeviceLocal` and secondary cached account partitions retain 100% of their records after another account's deletion.
- **SC-003**: Pending-change warning, stale-credential re-authentication, offline guard, and missing-config fallback are covered by automated unit and UI tests.

## Dependencies

- Depends on Features `006`, `007`, `008`, `009`, and `010`.

## Assumptions

- Sign-out continues to retain local account partitions untouched (`Feature 006`); only explicit Account Deletion purges data.
