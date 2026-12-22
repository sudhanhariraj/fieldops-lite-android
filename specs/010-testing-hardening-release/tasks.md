---

description: "Actionable TDD tasks for Feature 010 — Testing, Hardening, and Release Preparation"
---

# Tasks: Testing, Hardening, and Release Preparation

**Input**: Design documents from `specs/010-testing-hardening-release/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11.

## Phase 1: Hardening & End-to-End Reliability Tests (Red First)

- [x] T001 **Red/Test** (`FR-001`, `FR-002`, `FR-009`, `SC-001`): Update `SettingsScreenTest.kt`, `DashboardScreenTest.kt`, and `SyncStatusScreenTest.kt` to assert singular vs. plural sync/conflict counts (`R.plurals.*`) and non-duplicated `LOCAL_ONLY` copy in `SyncStatusScreen`, and add `app/src/test/kotlin/com/harid/fieldopslite/feature/sync/SyncConflictLifecycleIntegrationTest.kt` exercising offline task edits -> push failure -> delete/edit coalescing -> push/pull conflicts -> `KeepLocal` / `SaveAsNewTask` -> sync completion -> permanent tombstone retention -> account switch isolation end-to-end

## Phase 2: Hardening & Release Configuration Fixes

- [x] T002 **Green/Implement** (`FR-009`): Convert `sync_status_pending_summary`, `sync_status_conflicted_summary`, `settings_sync_pending`, `settings_sync_conflicted`, `dashboard_badge_pending`, and `dashboard_badge_conflicted` to `<plurals>` in `app/src/main/res/values/strings.xml`, add concise `sync_status_local_only_summary`, and update `SyncStatusScreen.kt`, `SettingsScreen.kt`, and `DashboardScreen.kt`
- [x] T003 **Green/Implement** (`FR-003`, `FR-008`, `SC-002`): Add `app/proguard-rules.pro` (clean R8 rules/hygiene referenced by `app/build.gradle.kts`) and harden `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` to exclude `fieldops_lite.db` (`domain="database"`) from cloud Auto Backup and D2D transfer
- [x] T004 Verify `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, and `connectedDebugAndroidTest` pass cleanly after hardening edits (`FR-008`, `SC-002`)

## Phase 3: Traceability Matrix, Skills Audit & Verified Screenshots

- [x] T005 **Audit** (`FR-001`, `FR-003`, `SC-001`): Compile full Feature `001`–`009` requirement traceability matrix in `specs/010-testing-hardening-release/verification-matrix.md` and run Clean Architecture boundary audit, `navigation-3` / `adaptive` / `edge-to-edge` / `jetpack-compose-performance` / `anr-audit-and-fix` / `android-permissions-security` / `r8-analyzer` / `play-policy-insights` reviews, `android studio analyze-file`, and `android analyze` on debug and release APKs
- [x] T006 **Screenshots** (`FR-005`, `FR-007`): Capture verified screenshots under `docs/screenshots/` covering core implemented screens (`Dashboard`, `Tasks`, `Task Detail`, `Settings`, `Account`, `Sync Status`, `Conflict Resolution`) from live emulator / Compose preview renders

## Phase 4: Portfolio `README.md`, Final Verification & PR

- [x] T007 **Docs** (`FR-004`–`FR-008`, `SC-002`–`SC-005`): Rewrite root `README.md` with accurate project overview, implemented Features `001`–`009`, stack, Clean Architecture overview, Room `v2` & Firestore data model + Security Rules summary, synchronization & conflict-resolution design, optional Firebase setup (`FirebaseNotConfigured` fallback), build/test verification commands & exact observed results, deferred checks (`detekt`, optional Node-based `tests/firestore-rules/`), screenshots, and explicit known limitations
- [x] T008 Run final `/speckit-analyze`, run all Gradle gates (`assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`), update `specs/README.md` marking Feature `009` `Done (Merged)` (`PR #11`, `7c5c365`) and Feature `010` `Done (PR Open)`, verify zero secrets/scratch tracked (`app/google-services.json` gitignored), commit cleanly on `feature/010-testing-hardening-release`, push, and raise PR targeting `main`
