# Feature Specification: Static Analysis and CI Workflow Tooling

**Feature Branch**: `feature/013-static-analysis-ci-tooling`
**Created**: 2026-12-22
**Status**: Clarified
**Input**: Enable the deferred Detekt static-analysis quality gate once compatible with the project Kotlin version, integrate it into local verification and CI, and eliminate CI workflow deprecation warnings while adding automated release verification checks.

## Clarifications

### Session 2026-12-22

- Q: Should Feature 013 add pre-release `dev.detekt:2.0.0-alpha.8` or keep `detekt` deferred under `AGENTS.md` §4 stable-only policy? -> A: Keep `detekt` explicitly deferred per `AGENTS.md` §4 & §12 (Detekt `1.23.8` lacks Kotlin `2.3.20` support and `2.0.0-alpha.8` is pre-release alpha without explicit owner pre-release override). Complete all stable CI workflow tooling items in Feature 013: upgrade `actions/setup-node` to `@v6` (`node-version: '24'`) to eliminate the GitHub Actions Node 20 deprecation warning, keep release R8 APK/AAB & `:app:analyzeReleaseR8Config` CI verification active (established in Feature `011`), and enforce workflow contracts via automated unit tests (`CiWorkflowToolingTest`).
- Q: Which automated release checks run in CI? -> A: PR and push CI runs `assembleRelease`, `bundleRelease`, and `:app:analyzeReleaseR8Config` alongside `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `firestore-rules`, and `connectedDebugAndroidTest` cleanly with zero workflow deprecation warnings.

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

- **FR-001**: System MUST enforce `AGENTS.md` §4 stable-only dependency policy (deferring `detekt` until a stable release supports Kotlin `2.3.20` rather than adding unapproved alpha releases).
- **FR-002**: CI workflow MUST run Android build (`assembleDebug`, `assembleRelease`, `bundleRelease`, `:app:analyzeReleaseR8Config`), unit tests, lint, formatting, Firestore Rules tests, and instrumented UI tests cleanly.
- **FR-003**: CI workflow configuration MUST upgrade Node runtime actions (`actions/setup-node@v6`, Node `24`) to eliminate Node 20 runtime deprecation warnings and be verified by automated contract tests.
- **FR-004**: Repository documentation (`README.md`, verification matrix, `specs/README.md`) MUST accurately reflect the CI tooling status and Detekt's deferred stable-release state.

## Success Criteria

- **SC-001**: Zero unapproved alpha/beta/RC static-analysis dependencies appear in `gradle/libs.versions.toml` or build scripts, and existing quality gates (`lintDebug`, `spotlessCheck`, `:app:analyzeReleaseR8Config`) pass cleanly.
- **SC-002**: CI workflow runs show zero Node 20 runtime deprecation annotations across all jobs (`android`, `ui-tests`, `firestore-rules`).

## Dependencies

- Depends on Feature `010` (`010-testing-hardening-release`) and stable Detekt release compatibility with the repository Kotlin compiler version (`AGENTS.md` §4 / §12).

## Assumptions

- `AGENTS.md` §4 forbids alpha/beta/RC tool dependencies without explicit owner approval; therefore this feature activates once a compatible stable release is published or approved.
