# Feature Specification: Testing, Hardening, and Release Preparation

**Feature Branch**: `feature/010-testing-hardening-release`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Verify implemented FieldOps Lite behavior, correct defects against approved requirements, and prepare accurate setup and portfolio documentation.

## Clarifications

### Session 2026-12-22

- Q: Which quality gates are configured vs. deferred under `AGENTS.md` §12 and `.specify/memory/constitution.md`? -> A: `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`, and `android` CLI checks (`android analyze`, `android studio analyze-file`, `android preview render`) are configured and executed. `detekt` remains deferred (Detekt 1.x lacks Kotlin 2.3 support; 2.x is alpha), and `tests/firestore-rules/` Node/Firebase Emulator Suite execution is documented as optional when Node.js/Firebase CLI are installed in the developer environment.
- Q: Which hardening fixes are in scope under `FR-009` without adding unrelated product features? -> A: Fix singular/plural sync & conflict copy (`<plurals>`) and duplicated `LOCAL_ONLY` text in `SyncStatusScreen`; add missing `app/proguard-rules.pro` referenced by `app/build.gradle.kts` (`release`) and verify `assembleRelease`; and harden `backup_rules.xml` / `data_extraction_rules.xml` to exclude `fieldops_lite.db` from cloud Auto Backup and D2D transfer so account-isolated local partitions, pending outbox operations, and conflict snapshots are never leaked or replayed across devices.
- Q: How should screenshots and clean-checkout verification be produced and verified? -> A: Capture verified PNG assets under `docs/screenshots/` directly from `Medium_Phone_API_37.0` / Compose preview renders of the actual implemented screens, verify clean-checkout build behavior with `app/google-services.json` gitignored (`FirebaseNotConfigured` safe fallback), and cite only observed commands and test results in `README.md` and `specs/010-testing-hardening-release/verification-matrix.md`.

## User Scenarios & Testing

### User Story 1 - Build and verify from a clean checkout (Priority: P1)

As a maintainer, I can follow documented setup instructions and verify the project from a clean checkout without relying on undocumented local state.

**Why this priority**: Reproducible verification is necessary for maintenance and credible release claims.

**Independent Test**: Follow the README setup and verification instructions and record each command and result, including safe `FirebaseNotConfigured` fallback when `app/google-services.json` is absent.

**Acceptance Scenarios**:

1. **Given** a clean checkout and documented prerequisites, **When** I follow setup instructions, **Then** the project builds without undocumented secrets or machine-specific files.
2. **Given** documented quality commands, **When** I run them, **Then** results are reported accurately, including unavailable or deferred checks.

### User Story 2 - Trust the implemented core flows (Priority: P1)

As a user and reviewer, I can verify the main task, offline, account, synchronization, and conflict journeys against their approved behavior.

**Why this priority**: The portfolio should demonstrate the actual product behavior and its failure handling.

**Independent Test**: Execute the end-to-end acceptance scenarios and inspect test evidence mapping every requirement in Features `001`–`009`.

**Acceptance Scenarios**:

1. **Given** offline and online test conditions, **When** I complete task, sync, and conflict resolution flows, **Then** persisted local/remote state matches the approved requirements.
2. **Given** cross-account, failed-outbox, backup-exclusion, and conflict scenarios, **When** I execute the relevant tests, **Then** ownership, permanent tombstones, and version-preservation requirements hold.

### User Story 3 - Understand project capabilities and limitations (Priority: P2)

As a reviewer, I can tell which features are implemented, how the app is structured, how to configure it, and what limitations remain.

**Why this priority**: Accurate documentation supports safe evaluation and future development.

**Independent Test**: Compare `README.md`, verification matrix, screenshots, and `specs/README.md` against the shipped app and observed test results.

**Acceptance Scenarios**:

1. **Given** a documented feature, **When** I compare it with the application, **Then** the documentation does not claim incomplete behavior as implemented.
2. **Given** a known limitation or deferred check, **When** I review project documentation, **Then** the limitation, deferred check, and reason are disclosed.

## Requirements

### Functional Requirements

- **FR-001**: The project MUST have automated coverage for task validation and use cases, local persistence and outbox atomicity, authentication state, remote security and revision behavior, synchronization, conflict resolution, and critical UI flows across Features `001`–`009`, mapped explicitly in a verification matrix.
- **FR-002**: Reliability verification MUST cover offline use, connectivity restoration, retry, duplicate work, partial failure, interruption, authentication expiration, logout with pending changes, account switching, conflict resolution, and remote deletion (including an end-to-end offline -> fail -> edit/delete -> conflict -> resolve lifecycle test).
- **FR-003**: Architecture, security, and release-configuration review MUST verify presentation/domain/data boundaries, repository contracts, coroutine lifecycle handling, transactional persistence, background execution, remote security rules, account isolation, R8/ProGuard config hygiene (`app/proguard-rules.pro`, `assembleRelease`), and database cloud-backup exclusion (`backup_rules.xml`, `data_extraction_rules.xml`).
- **FR-004**: The project MUST document only quality checks that are configured and actually executed; deferred checks (`detekt`) and optional environment-dependent suites (`tests/firestore-rules/` Node tests) MUST state their status and exact reason.
- **FR-005**: `README.md` documentation MUST describe project overview, implemented features (`001`–`009`), technology stack, Clean Architecture structure, local Room (`v2`) and remote Firestore data models, synchronization and conflict-resolution design, optional Firebase setup (`FirebaseNotConfigured` fallback), build/test instructions, verified screenshots (`docs/screenshots/`), and known limitations.
- **FR-006**: Documentation MUST distinguish implemented, optional/deferred, and excluded behavior accurately.
- **FR-007**: Portfolio materials (screenshots under `docs/screenshots/`, architecture explanation, synchronization design, verification matrix) MUST reflect verified application builds and observed test results.
- **FR-008**: Final acceptance MUST include verified `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`, `android` CLI checks, app launch, core flow verification, and documented verification of `firestore.rules`.
- **FR-009**: Hardening MUST fix only defects/polish needed to satisfy existing approved requirements (such as singular/plural sync summaries, eliminating duplicated `LOCAL_ONLY` text in `SyncStatusScreen`, adding missing `app/proguard-rules.pro`, and excluding local DB from Auto Backup) and MUST NOT introduce unrelated product features.

### Edge Cases

- A check (`detekt`, Node/Firebase Emulator Suite) is deferred or requires external tooling not installed locally.
- Clean checkout builds without `app/google-services.json` (`FirebaseNotConfigured` safe fallback).
- Unencrypted cloud Auto Backup restoring `fieldops_lite.db` across devices would risk replaying stale outbox operations or leaking isolated local partitions; excluded via backup rules.
- Singular vs. plural counts (`1 pending change`, `1 conflict`) vs. `N > 1` counts on Dashboard, Settings, and Sync Status screens.

### Key Entities

- **Verification record**: Command, environment, result, counts, and date actually observed in `specs/010-testing-hardening-release/verification-matrix.md`.
- **Known limitation**: Documented gap or explicit exclusion (`README.md`) and its impact.
- **Portfolio artifact**: Verified screenshot PNGs (`docs/screenshots/`), architecture/sync documentation (`README.md`), and backlog tracker (`specs/README.md`).

## Success Criteria

### Measurable Outcomes

- **SC-001**: 100% of functional requirements across Features `001`–`009` map to named automated tests or documented verification records in `verification-matrix.md`.
- **SC-002**: Both `assembleDebug` and `assembleRelease` build cleanly without committing secrets (`app/google-services.json` remains gitignored), and Room DB is excluded from Auto Backup.
- **SC-003**: Every reported quality-gate and emulator result in `README.md` and `specs/README.md` matches executed commands from the release verification run.
- **SC-004**: `README.md` has zero claims contradicting the shipped code, security rules, or observed test results.
- **SC-005**: All known limitations, exclusions, and deferred checks (`detekt`, Node-dependent Firestore Rules Emulator run) are clearly disclosed.

## Assumptions

- This feature validates, hardens, and documents Features `001`–`009`; no new product capabilities are introduced.
- `AGENTS.md` §12 defines configured vs. deferred quality gates (`detekt` deferred until stable Kotlin 2.3 support).
- Existing `tests/firestore-rules/firestore.rules.test.mjs` remains runnable whenever Node.js + Firebase Emulator are available.

## Dependencies

- Depends on Features `001`–`009` (all merged to `main`).
- Final feature in the 10-feature FieldOps Lite backlog.

## Explicit Exclusions

- New product features unrelated to defects or existing acceptance criteria.
- Release keystore creation / Play Store signing secrets committed to Git.
- Changing release minification behavior unexpectedly without full Play verification (`isMinifyEnabled` stays documented accurately as `false` with `app/proguard-rules.pro` present).
