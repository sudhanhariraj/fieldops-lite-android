---

description: "Actionable TDD tasks for Feature 013 — Static Analysis and CI Workflow Tooling"
---

# Tasks: Static Analysis and CI Workflow Tooling

**Input**: Design documents from `specs/013-static-analysis-ci-tooling/`

## Phase 1: Workflow Contract Tests (Red First)

- [x] T001 **Red/Test** (`FR-001`–`FR-003`, `SC-001`, `SC-002`): Add `app/src/test/kotlin/com/harid/fieldopslite/buildconfig/CiWorkflowToolingTest.kt` verifying `gradle/libs.versions.toml` contains zero alpha/beta/RC versions and `.github/workflows/android-ci.yml` uses `actions/setup-node@v6` with `node-version: '24'`, zero deprecated `setup-node@v4` references, and runs `assembleDebug`, `assembleRelease`, `bundleRelease`, `:app:analyzeReleaseR8Config`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`, and `firestore-rules`

## Phase 2: CI Upgrade & Verification (Green)

- [x] T002 **Green/Implement** (`FR-003`, `SC-002`): Update `.github/workflows/android-ci.yml` `firestore-rules` job to `actions/setup-node@v6` with `node-version: '24'` and verify T001 passes
- [x] T003 **Verify & Docs** (`FR-002`, `FR-004`): Run `.\gradlew.bat spotlessApply spotlessCheck testDebugUnitTest lintDebug assembleDebug`, update `README.md` and `specs/README.md` (documenting Detekt `2.0.0-alpha.8` deferred per `AGENTS.md` §4 and CI Node 24 upgrade), commit on `feature/013-static-analysis-ci-tooling`, push, raise PR, and watch CI pass
