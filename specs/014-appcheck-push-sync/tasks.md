---

description: "Actionable TDD tasks for Feature 014 — Firebase App Check and Push-Triggered Sync"
---

# Tasks: Firebase App Check and Push-Triggered Sync

**Input**: Design documents from `specs/014-appcheck-push-sync/`

## Phase 1: Failing Tests (Red First)

- [x] T001 **Red/Test** (`FR-003`, `FR-004`, `SC-002`): Add `HandlePushSyncSignalUseCaseTest` and `PushSyncPayloadParserTest` verifying silent sync scheduling triggers ONLY when `AuthSession.Authenticated` matches `signal.targetAccountId`, ignores blank/malformed payloads or `Unauthenticated`/`SessionExpired`/cross-account signals with zero scheduling calls, and parses `{ "type": "sync_tasks", "ownerId": ... }` safely
- [x] T002 **Red/Test** (`FR-001`, `FR-002`, `SC-001`): Add `FirebaseAppCheckCoordinatorTest` verifying App Check installation runs only once when Firebase is configured, skips safely without throwing when `FirebaseApp` is unconfigured (`app/google-services.json` absent), and handles provider errors gracefully without crashing app startup

## Phase 2: Dependencies, Domain, Data & App Wiring (Green)

- [x] T003 **Green/Deps** (`FR-001`, `AGENTS.md` §4): Add official Firebase BoM artifacts `firebase-appcheck-playintegrity`, `firebase-appcheck-debug` (`debugImplementation`), and `firebase-messaging` to `gradle/libs.versions.toml` and `app/build.gradle.kts` (updating `CiWorkflowToolingTest` / dependency catalog as needed; zero pre-release versions)
- [x] T004 **Green/Domain & Data** (`FR-003`, `FR-004`): Add `PushSyncSignal`, `HandlePushSyncSignalUseCase`, `PushSyncPayloadParser`, and non-exported `FieldOpsMessagingService` (`AndroidManifest.xml` `exported="false"`)
- [x] T005 **Green/App Check** (`FR-001`, `FR-002`): Add `AppCheckInitializer` / `FirebaseAppCheckCoordinator` in `core/firebase`, variant-specific `BuildTypeAppCheckModule` in `app/src/debug` (`DebugAppCheckProviderFactory`) and `app/src/release` (`PlayIntegrityAppCheckProviderFactory`), wire safe initialization in `FieldOpsApplication.onCreate()`, and verify T001–T002 pass

## Phase 3: Reviews, Verification, Docs & PR

- [x] T006 **Audit & Verify** (`SC-001`, `SC-002`): Run Clean Architecture boundary scan, `android-permissions-security` & `android-intent-security` manifest/service check (`exported="false"`), `r8-analyzer` / `android analyze` on shrunk release APK, `.\gradlew.bat spotlessApply spotlessCheck testDebugUnitTest lintDebug assembleDebug assembleRelease bundleRelease connectedDebugAndroidTest`, update `README.md`, `verification-matrix.md`, `specs/014-appcheck-push-sync/tasks.md`, and `specs/README.md`, commit on `feature/014-appcheck-push-sync`, push, raise PR, watch CI pass, and merge to `main`
