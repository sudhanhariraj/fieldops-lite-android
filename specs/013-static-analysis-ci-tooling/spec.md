# Feature Specification: Static Analysis and CI Workflow Tooling

**Feature Branch**: `feature/013-static-analysis-ci-tooling`
**Created**: 2026-12-22
**Status**: Draft
**Input**: Enable the deferred Detekt static-analysis quality gate once compatible with the project Kotlin version, integrate it into local verification and CI, and eliminate CI workflow deprecation warnings while adding automated release verification checks.

## Clarifications Needed

- **Detekt Version & Ruleset Policy** `[NEEDS CLARIFICATION]`: Wait for Detekt 2.x stable supporting the active Kotlin version (per `AGENTS.md` §4 stable-only policy), or evaluate exact baseline rule thresholds (complexity, Compose-friendly rules, max-issues policy) once stable is published?
- **Automated CI Release Verification Scope** `[NEEDS CLARIFICATION]`: Should CI run minified `assembleRelease` (unsigned) on every PR in addition to `assembleDebug`?

## User Scenarios & Testing

### User Story 1 - Run local and CI static analysis cleanly (Priority: P1)

As a maintainer, I can run static analysis locally and in CI alongside lint and formatting checks so complexity, dead code, and correctness smells are caught automatically before review.

**Why this priority**: Completing `./gradlew detekt` closes the final deferred Definition-of-Done check from `AGENTS.md` §12 and `specs/010-testing-hardening-release/verification-matrix.md`.

**Independent Test**: Run the static-analysis Gradle check across all Kotlin sources and tests and confirm zero unaddressed violations and passing CI execution.

**Acceptance Scenarios**:

1. **Given** a stable Kotlin-compatible static analyzer configured via the version catalog, **When** running the check locally and in CI, **Then** all source sets pass with zero errors and any justified suppressions are explicitly documented.

---

### User Story 2 - Keep CI workflows warning-free and covering release builds (Priority: P2)

As a maintainer, CI runs cleanly using current supported GitHub Actions runtimes without deprecation annotations and verifies release build packaging automatically.

**Why this priority**: Ensures CI remains maintainable on future runner upgrades and prevents release-only build regressions.

**Independent Test**: Trigger workflow runs on PRs and confirm zero runtime deprecation warnings and green Android build, unit tests, lint, formatting, static analysis, Firestore rules, and instrumented UI tests.

**Acceptance Scenarios**:

1. **Given** updated workflow actions (`setup-node` Node 24+ native version, current JDK/checkout actions) and a release verification step, **When** CI executes on a PR, **Then** all jobs pass with zero workflow runtime deprecation warnings.

### Edge Cases

- Compose `@Composable` PascalCase function names triggering non-Compose naming rules unless configured appropriately.
- Pre-release alpha/RC static analysis plugins remain forbidden under `AGENTS.md` §4 unless explicitly approved.

## Requirements

### Functional Requirements

- **FR-001**: System MUST configure a stable static analysis tool compatible with the project Kotlin version in the version catalog without using pre-release artifacts unapproved by the owner.
- **FR-002**: Static analysis MUST run in CI alongside debug build, unit tests, lint, and formatting checks.
- **FR-003**: CI workflow configuration MUST resolve Node runtime deprecation warnings and verify release build compilation cleanly.
- **FR-004**: Repository documentation (`README.md`, verification matrix, `AGENTS.md` status note) MUST be updated once static analysis is active.

## Success Criteria

- **SC-001**: `./gradlew detekt` completes cleanly locally and in CI with zero violations.
- **SC-002**: CI runs show zero deprecation annotations across all jobs (`android`, `ui-tests`, `firestore-rules`).

## Dependencies

- Depends on Feature `010` (`010-testing-hardening-release`) and stable Detekt release compatibility with the repository Kotlin compiler version (`AGENTS.md` §4 / §12).

## Assumptions

- `AGENTS.md` §4 forbids alpha/beta/RC tool dependencies without explicit owner approval; therefore this feature activates once a compatible stable release is published or approved.
