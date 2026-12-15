# Feature Specification: Firebase Remote Data

**Feature Branch**: `005-firebase-remote-data`
**Created**: 2026-12-15
**Status**: Draft
**Input**: Add a secure, user-scoped remote task store and revision-aware operations that can report concurrent edits without overwriting data silently.

## User Scenarios & Testing

### User Story 1 - Store and retrieve my remote tasks (Priority: P1)

As an authenticated user, my task changes can be stored remotely and retrieved under my account.

**Why this priority**: Remote task access is required before background synchronization can be built.

**Independent Test**: With an authenticated test identity, create, read, and update a task remotely, then verify a second request returns the committed task.

**Acceptance Scenarios**:

1. **Given** an authenticated user, **When** a valid task is created remotely, **Then** it is stored under that user's task collection.
2. **Given** a task owned by the signed-in user, **When** it is retrieved, **Then** the returned task maps to the expected domain values.
3. **Given** a task owned by another user, **When** the current user requests it, **Then** access is denied and no data is disclosed.

### User Story 2 - Detect concurrent edits (Priority: P1)

As a user, a concurrent remote edit is reported so my local work is not silently overwritten.

**Why this priority**: Synchronization must preserve both versions when devices edit the same task.

**Independent Test**: Read a task at revision N, commit a competing update, then submit an update based on N and verify conflict is returned without changing the competing result.

**Acceptance Scenarios**:

1. **Given** the expected revision matches, **When** I update a task, **Then** the remote task is updated and its revision increments.
2. **Given** the expected revision is stale, **When** I update a task, **Then** the update is rejected as a recognizable conflict and the remote version remains unchanged.

### User Story 3 - Enforce remote ownership (Priority: P1)

As a user, remote access controls prevent me from reading or changing another user's tasks.

**Why this priority**: Client behavior alone cannot protect personal task data.

**Independent Test**: Run security-rule tests with authenticated owner, different authenticated user, and unauthenticated identities.

**Acceptance Scenarios**:

1. **Given** no authenticated identity, **When** a task read or write is attempted, **Then** access is denied.
2. **Given** an authenticated identity, **When** it accesses another user's task path or changes ownership, **Then** access is denied.

## Requirements

### Functional Requirements

- **FR-001**: Remote task records MUST be scoped beneath the authenticated owner's task collection at `users/{userId}/tasks/{taskId}`.
- **FR-002**: The remote service MUST support create, read, update, and retrieval of remote task changes needed by synchronization.
- **FR-003**: Remote task data MUST be mapped separately from domain task data; remote-specific types MUST NOT cross into the domain layer.
- **FR-004**: Every remote task MUST have an integer revision that changes on each accepted mutation.
- **FR-005**: An update MUST validate the caller's expected base revision atomically with the write.
- **FR-006**: A matching revision MUST commit the update and increment the revision.
- **FR-007**: A stale revision MUST return a recognizable conflict and MUST NOT overwrite the remote version.
- **FR-008**: Access MUST require authentication and enforce owner-only read/write, immutable ownership, required fields, and valid task values where enforceable.
- **FR-009**: Remote errors MUST be mapped to stable domain outcomes without exposing backend exception types outside the data layer.
- **FR-010**: Security rules and revision behavior MUST have automated tests using an emulator or an equivalent isolated test environment.
- **FR-011**: Repository setup MUST not include private service-account credentials or embedded secrets.

### Clarification Required Before Planning

- **[NEEDS CLARIFICATION: remote deletion]**: Should remote deletion be represented only by a tombstone, and what is the retention/cleanup rule?
- **[NEEDS CLARIFICATION: change feed]**: What scale and maximum offline interval must remote change retrieval support, and is a server timestamp cursor sufficient or is a stronger cursor contract required?
- **[NEEDS CLARIFICATION: Firebase project setup]**: Which repository-safe Firebase configuration convention and emulator workflow will be used? Do not add credentials to source control.

### Edge Cases

- Duplicate create request for an existing task ID.
- Update races with another update or a deletion.
- Malformed or older remote document missing a newly required field.
- User attempts to mutate the owner field.
- Connectivity or authentication fails during a transaction.
- Remote revision is missing, invalid, or outside supported bounds.

### Key Entities

- **Remote task record**: Owner-scoped representation of a task and its revision.
- **Remote change cursor**: Position used to retrieve later remote changes.
- **Revision conflict**: Rejected mutation containing enough remote state for later resolution.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Authenticated create/read/update scenarios return the committed task for the correct owner.
- **SC-002**: A stale-revision update never changes the remote record and returns a conflict result in every race test.
- **SC-003**: Security-rule tests deny unauthenticated and cross-user reads and writes and owner mutation.
- **SC-004**: Domain and presentation code can compile without importing Firebase types.
- **SC-005**: No private credentials are needed in a clean checkout to run the documented local test workflow.

## Assumptions

- Firebase Authentication supplies the stable owner ID defined by Feature 004.
- Cloud Firestore is the intended remote store from the shared product context; its implementation is decided in the plan.
- Feature 002 defines task fields and ownership semantics.

## Dependencies

- Depends on Features 002 and 004.
- Unblocks Feature 006.

## Explicit Exclusions

- WorkManager scheduling or synchronization orchestration.
- Conflict-resolution UI or automatic merge policy.
- Team access, sharing, analytics, and remote account administration.
