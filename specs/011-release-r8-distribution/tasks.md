---

description: "Actionable TDD tasks for Feature 011 — Release Hardening, R8 Minification, and Play Distribution"
---

# Tasks: Release Hardening, R8 Minification, and Play Distribution

**Input**: Design documents from `specs/011-release-r8-distribution/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (`AGENTS.md` §11).

## Phase 1: Verification Contract Tests (Red First)

- [x] T001 **Red/Test** (`FR-001`, `FR-003`, `FR-004`, `SC-003`): Add `app/src/test/kotlin/com/harid/fieldopslite/buildconfig/ReleaseDistributionConfigTest.kt` verifying `.gitignore` ignores `keystore.properties` / `*.jks` / `*.keystore` / `*.p12` / `google-services.json`, `app/build.gradle.kts` enables AGP 9.3+ `optimization { enable = true }` + `proguardFiles("proguard-rules.pro")`, supports externalized optional signing (`FIELDOPS_KEYSTORE_*` env vars or `keystore.properties`) without hardcoded secrets, keeps `versionCode = 1` / `versionName = "1.0"`, and `app/proguard-rules.pro` has no forbidden global disable or blanket package-wide keep rules

## Phase 2: R8 Enabling, Signing Configuration & CI Integration (Green)

- [x] T002 **Green/Implement** (`FR-001`, `FR-003`, `FR-004`, `SC-003`): Update `.gitignore` for keystore artifacts (`*.jks`, `*.keystore`, `*.p12`, `keystore.properties`) and update `app/build.gradle.kts` `release` build type with AGP 9.3+ `optimization { enable = true }`, `proguardFiles("proguard-rules.pro")`, and optional `signingConfig` resolved from environment variables or untracked `keystore.properties` with clean unsigned fallback
- [x] T003 **Audit/R8** (`FR-001`, `FR-002`, `FR-005`, `SC-001`, `SC-004`): Run `.\gradlew.bat assembleRelease bundleRelease :app:analyzeReleaseR8Config`, inspect R8 keep rules and `mapping.txt` via `r8-analyzer` skill checks, refine `app/proguard-rules.pro` only if strictly needed (preserving zero blanket wildcards), and verify T001 tests pass
- [x] T004 **CI/Implement** (`FR-003`–`FR-005`): Update `.github/workflows/android-ci.yml` `android` job to run `assembleRelease` & `bundleRelease`, decode/use optional GitHub Actions signing secrets (`FIELDOPS_KEYSTORE_BASE64`, `FIELDOPS_KEYSTORE_PASSWORD`, `FIELDOPS_KEY_ALIAS`, `FIELDOPS_KEY_PASSWORD`) safely when configured, and archive `app/build/outputs/mapping/release/mapping.txt` cleanly

## Phase 3: Audits, Shrunk-Release Emulator Verification & Documentation

- [x] T005 **Audit** (`FR-006`): Run `play-policy-insights` pre-submission audit, `android analyze` on shrunk release APK, `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug spotlessCheck`, and verify clean-checkout builds without signing credentials or `app/google-services.json`
- [x] T006 **Emulator** (`FR-002`, `SC-002`): Build an ephemerally signed (scratch keystore outside repo) R8-shrunk release APK, install on Android emulator, verify app launch and core user flows (Dashboard, Task List, Create/Edit Task, Task Detail, Settings, Account, Sync Status) with zero obfuscation/serialization/Hilt/Room runtime errors, and re-run `connectedDebugAndroidTest`
- [x] T007 **Docs & PR** (`FR-006`): Update `README.md`, `specs/011-release-r8-distribution/tasks.md`, and `specs/README.md` accurately with observed R8/release results, verify clean `git status`, commit on `feature/011-release-r8-distribution`, push, and raise PR targeting `main`
