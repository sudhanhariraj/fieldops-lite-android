# Feature Specification: Conflict Resolution and Reliability

**Feature Branch**: `009-conflict-resolution-reliability`
**Created**: 2026-12-15
**Status**: Draft
**Input**: Let users inspect and explicitly resolve task conflicts while hardening retries, deletion, and account lifecycle edge cases.

## User Scenarios & Testing

### User Story 1 - Understand a conflict (Priority: P1)

As a user, I can compare the local and remote versions of a conflicted task and understand what changed.

**Why this priority**: Users need enough information to make an informed resolution choice.

**Independent Test**: Seed different local and remote versions and verify the conflict view identifies both versions, differing fields, and relevant revision/time information.

**Acceptance Scenarios**:

1. **Given** a task is conflicted, **When** I open its conflict view, **Then** I can inspect local and remote values and see which fields differ.
2. **Given** a task is not conflicted, **When** I open task details, **Then** conflict actions are not presented as available.

### User Story 2 - Choose how to resolve (Priority: P1)

As a user, I can explicitly keep the local version, accept the remote version, or review and manually resolve a conflict.

**Why this priority**: No version should be discarded without the user's deliberate choice.

**Independent Test**: Exercise each resolution action and verify persisted local state, next remote revision behavior, and cleared or retained conflict state.

**Acceptance Scenarios**:

1. **Given** a conflict, **When** I choose to keep local, **Then** the local version is preserved and submitted against the current remote revision through the normal conflict-safe flow.
2. **Given** a conflict, **When** I choose the remote version, **Then** the local task is updated to the selected remote version and its resolution is persisted.
3. **Given** a conflict, **When** I manually review and save a resolution, **Then** the resulting task is explicit and no unresolved version is silently discarded.

### User Story 3 - Recover from lifecycle edge cases (Priority: P2)

As a user, retries, account changes, deletions, and app termination do not corrupt task ownership or conflict state.

**Why this priority**: Reliability depends on safe behavior outside the normal sync path.

**Independent Test**: Simulate the defined lifecycle cases and verify pending work and owner boundaries remain consistent.

**Acceptance Scenarios**:

1. **Given** logout or account switch during synchronization, **When** the transition completes, **Then** work is not applied under a different account.
2. **Given** a task is deleted while an update is pending, **When** synchronization resumes, **Then** the deletion policy wins without resurrecting stale content.
3. **Given** app termination during conflict resolution, **When** the app restarts, **Then** the conflict or committed resolution is recoverable and unambiguous.

### User Story 4 - Understand synchronization status (Priority: P2)

As a user, I can distinguish synced, pending, synchronizing, failed, and conflicted work and see the last successful sync when available.

**Why this priority**: Honest status reduces uncertainty without promising immediate background execution.

**Independent Test**: Drive each sync state and verify the status presentation matches persisted synchronization state.

**Acceptance Scenarios**:

1. **Given** each supported sync state, **When** I inspect the task or sync summary, **Then** a matching understandable label is shown.
2. **Given** no successful sync has occurred, **When** I inspect status, **Then** the app does not fabricate a last-sync time.

## Requirements

### Functional Requirements

- **FR-001**: A conflict view MUST show the local version, remote version, differing fields, and relevant revision and timestamp information available from synchronization.
- **FR-002**: Users MUST be able to explicitly keep local, accept remote, or review and manually save a resolved version.
- **FR-003**: Each resolution MUST be durable and safe to retry; it MUST use the current remote revision contract and MUST NOT silently overwrite a newer remote edit.
- **FR-004**: The app MUST preserve unresolved local and remote versions until a resolution is committed.
- **FR-005**: The app MUST present understandable synced, pending, synchronizing, failed, and conflicted states and last successful sync time where available.
- **FR-006**: The app MUST not claim immediate synchronization; background execution is best effort.
- **FR-007**: Repeated edits, deletion while updates are pending, repeated conflicts, authentication expiration, logout, account switch, remote deletion, and app termination MUST have defined safe outcomes.
- **FR-008**: An operation belonging to one account MUST never execute under another account during logout, switching, retry, or process recovery.
- **FR-009**: Resolution and lifecycle behavior MUST be covered by automated domain, data, presentation, and UI tests as applicable.
- **FR-010**: Conflict UI MUST be accessible, adapt to supported window sizes and enlarged text, and provide a clear way to return without resolving.

### Clarification Required Before Planning

- **[NEEDS CLARIFICATION: conflict comparison]**: Which task fields count as conflicting, and should non-overlapping local/remote edits be merged automatically or always sent to the user?
- **[NEEDS CLARIFICATION: manual resolution]**: Which fields can users edit during manual resolution, and should the resolution be saved as a new revision immediately or queued for synchronization?
- **[NEEDS CLARIFICATION: remote deletion]**: If a remote task is deleted while local edits exist, which explicit resolution choices should be offered?

### Edge Cases

- Remote revision changes again while the user is reviewing a conflict.
- The user leaves conflict review without selecting an action.
- A resolution commits remotely but the app stops before local acknowledgement.
- The user edits or deletes the task during conflict review.
- A conflict belongs to a previous account after account switching.
- One version contains a field no longer supported by the current app.

### Key Entities

- **Conflict comparison**: Local and remote snapshots and their differing fields.
- **Resolution choice**: The user's explicit decision about which task values to retain.
- **Resolution operation**: Durable, owner-scoped work that applies the chosen result safely.
- **Synchronization status**: User-facing state derived from persisted sync outcomes.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Users can inspect both versions and all detected differences before choosing a resolution.
- **SC-002**: Each resolution choice is persisted and survives process restart without losing either version before commit.
- **SC-003**: A newer remote edit during review produces a new conflict rather than a silent overwrite.
- **SC-004**: All lifecycle edge-case tests preserve owner isolation and pending work.
- **SC-005**: Sync status labels match the underlying state for every defined status scenario.

## Assumptions

- Feature 008 exposes durable conflict snapshots and synchronization state.
- Feature 007's revision contract is authoritative for accepting a resolution.
- The exact merge and deletion policies remain clarification items.

## Dependencies

- Depends on Features 002, 006, 007, and 008.
- Unblocks final review in Feature 010.

## Explicit Exclusions

- Automatic last-write-wins resolution.
- Collaborative multi-user editing or comments.
- Guaranteed immediate background synchronization.
