# Feature Specification: Release Hardening, R8 Minification, and Play Distribution

**Feature Branch**: `feature/011-release-r8-distribution`
**Created**: 2026-12-22
**Status**: Clarified
**Input**: Enable full release code shrinking, obfuscation, and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`), verify production behavior on shrunk release artifacts, and configure secure non-committed release signing and distribution readiness.

## Clarifications

### Session 2026-12-22

- Q: How should release signing work across local release builds and CI without committing secrets? -> A: Support optional externalized release signing via GitHub Actions secrets / environment variables (`FIELDOPS_KEYSTORE_PATH` or `FIELDOPS_KEYSTORE_BASE64`, `FIELDOPS_KEYSTORE_PASSWORD`, `FIELDOPS_KEY_ALIAS`, `FIELDOPS_KEY_PASSWORD`) AND local untracked `keystore.properties`, falling back cleanly to unsigned release APK/AAB builds when credentials are absent so clean checkouts and fork/unconfigured PR builds succeed without secrets (`FR-003`, `FR-004`).
- Q: What R8 optimization, symbolication, and shrunk-APK verification scope should Feature 011 enforce? -> A: Enable both `isMinifyEnabled = true` and `isShrinkResources = true` on `release`, preserve generated R8 `mapping.txt` build outputs (not committed to Git; uploaded as CI build artifact when CI release runs and documented for Play Console upload), keep `app/proguard-rules.pro` minimal and audited (`r8-analyzer` + `android analyze`), and verify the shrunk release APK installs, launches, and passes core navigation/task/sync/account smoke verification on the emulator.
- Q: How should version numbers and release tagging (`v1.0.0`) be handled in Feature 011? -> A: Keep `versionCode = 1` and `versionName = "1.0"` as the v1.0 release baseline, add Play policy / Data Safety & release verification documentation (`play-policy-insights` audit), and defer creating the `v1.0.0` git tag on `main` until after the Feature 011 PR merges.

## User Scenarios & Testing

### User Story 1 - Shrink, obfuscate, and optimize release builds without runtime regressions (Priority: P1)

As a maintainer, I want the release build to enable code shrinking, obfuscation, and resource shrinking while preserving every runtime, serialization, persistence, dependency injection, and navigation behavior, so production binaries are small and hardened without crashing in the field.

**Why this priority**: Feature `010` created `app/proguard-rules.pro` and audited manifest hygiene, but intentionally kept `isMinifyEnabled = false`; enabling full shrinking requires explicit keep-rule validation and shrunk-APK verification.

**Independent Test**: Build a minified release artifact, inspect rule coverage (including consumer rules and reflection/serialization boundaries), and run end-to-end smoke/instrumentation verification against the shrunk APK covering app launch, task CRUD, offline sync, conflict resolution, and account flows.

**Acceptance Scenarios**:

1. **Given** release minification and resource shrinking are enabled, **When** building the release APK and App Bundle, **Then** both succeed cleanly without missing-class errors or unsafe broad package-wide keep rules.
2. **Given** the minified release APK installed on a device or emulator, **When** navigating all top-level and detail screens, persisting tasks locally, running background sync, and parsing/serializing navigation routes and remote payloads, **Then** all flows succeed identically to debug builds without `ClassNotFoundException`, serialization errors, or obfuscation crashes.

---

### User Story 2 - Sign release artifacts securely without committing secrets (Priority: P1)

As a release maintainer, I can build signed release APKs and Android App Bundles using externalized keystore configuration without committing any keystore files, passwords, or service credentials to version control.

**Why this priority**: Unsigned release artifacts cannot be distributed through Google Play or verified via production-signed updates.

**Independent Test**: Verify clean checkouts without signing credentials still build debug and unsigned/fallback verification targets safely, while providing valid untracked signing inputs produces verifiable signed release APK and App Bundle outputs.

**Acceptance Scenarios**:

1. **Given** a clean checkout with no keystore file or signing environment variables, **When** running standard debug builds, tests, lint, formatting checks, and CI verification, **Then** all checks pass cleanly without requiring release secrets.
2. **Given** valid untracked signing configuration (keystore path, alias, store password, key password), **When** building signed release deliverables, **Then** signed release APK and App Bundle artifacts are generated and verified, while `.gitignore` prevents accidental commits of keystores or properties files.

---

### User Story 3 - Verify distribution readiness and tag v1.0 release (Priority: P2)

As a product owner, I have verified manifest/permission/Play policy compliance, updated release documentation accurately, and a repeatable release checklist before publishing or tagging a versioned release.

**Why this priority**: Ensures shipped artifacts, documentation, and Play Console metadata match actual app behavior.

**Independent Test**: Run APK/AAB analyzer checks, Play policy audit checks, and verify release documentation and changelog/tag checklist.

**Acceptance Scenarios**:

1. **Given** the minified signed release bundle and APK, **When** auditing permissions, backup exclusions, Data Safety disclosures, and APK/AAB structure, **Then** zero undeclared permissions or release blockers exist.

### Edge Cases

- Clean checkout without `keystore.properties` or signing environment variables must not fail `assembleDebug`, `testDebugUnitTest`, or `lintDebug`.
- Obfuscation stripping serialization classes, navigation route keys, Hilt-injected workers, or Room type converters.
- Missing `google-services.json` during minified release builds must still fail safely or preserve documented clean-checkout behavior.

## Requirements

### Functional Requirements

- **FR-001**: System MUST enable release code shrinking/obfuscation and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) with minimal, justified keep rules.
- **FR-002**: System MUST verify zero regressions in shrunk release artifacts across Navigation 3 routes, serialization, local database schemas/migrations, dependency injection, background workers, and remote client wrappers.
- **FR-003**: System MUST support externalized release signing via untracked local `keystore.properties` or environment variables / CI secrets (`FIELDOPS_KEYSTORE_*`) without committing keystores, passwords, or secrets, falling back cleanly to unsigned release builds when credentials are absent.
- **FR-004**: Clean checkouts without release signing secrets or `app/google-services.json` MUST continue passing `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `assembleRelease`, and `bundleRelease`.
- **FR-005**: System MUST support building, analyzing, and preserving R8 `mapping.txt` symbolication outputs alongside both release APK and Android App Bundle deliverables.
- **FR-006**: Release documentation, `README.md`, `verification-matrix.md`, and Play Console policy/Data Safety guidance MUST accurately reflect minified, optionally signed release behavior (`versionCode = 1`, `versionName = "1.0"`, with `v1.0.0` tagged on `main` post-merge).

## Success Criteria

- **SC-001**: `assembleRelease` and `bundleRelease` succeed with R8 minification and resource shrinking enabled.
- **SC-002**: Shrunk release APK passes launch and core-flow verification on device/emulator with zero obfuscation/reflection failures.
- **SC-003**: Zero signing secrets, keystores, or Firebase credentials are tracked by Git.
- **SC-004**: APK/AAB size reduction and R8 keep-rule audit show zero overly broad package-wide keep rules where library consumer rules apply.

## Dependencies

- Depends on Feature `010` (`010-testing-hardening-release`).

## Assumptions

- `app/proguard-rules.pro` created in Feature `010` serves as the baseline R8 configuration file.
- Standard `AGENTS.md` §4, §11, §12, and Play Policy hygiene rules apply during planning and verification.
