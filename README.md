# FieldOps Lite

An **offline-first Android task management application** built in **Kotlin** and **Jetpack Compose**, architected with **MVVM + Clean Architecture**, **Navigation 3**, **Room**, **WorkManager**, **Hilt**, and **Firebase** (Authentication + Cloud Firestore).

FieldOps Lite works immediately out of the box without sign-in (`OwnerScope.DeviceLocal`) and supports optional account-scoped cloud synchronization (`OwnerScope.Account(userId)`) with durable outbox retries, permanent deletion tombstones, explicit conflict resolution, and strict partition isolation.

---

## Implemented Features (Features `001`–`014`)

- **Core Task Workflows (`002`, `003`, `005`)**:
  - **Dashboard**: Live workload KPI summary (`Total`, `To do`, `In progress`, `Completed`), overdue highlight strip, upcoming tasks list with 1-tap quick-status cycling, live sync status pill, and extended quick-create FAB.
  - **Task List**: Case-insensitive title/description search, status/priority filter chips, deterministic sorting (`Created`, `Priority`, `Due date`), task counts, and empty/no-results states.
  - **Task Detail & Form**: Full metadata card, segmented status switcher, conflict banner/edit guard when conflicted, create/edit validation (`120`-char title, `2000`-char description), due-date quick chips + Material 3 `DatePickerDialog`, unsaved-changes discard guard, and delete confirmation dialog.
- **Cobalt-Blue Material 3 Design System & Adaptive UI (`004`, `005`)**:
  - Semantic light/dark color palettes, tabular numerals, pill (`extraLarge`) primary/outlined CTAs, elevated `NavigationBar` on compact screens and `NavigationRail` on expanded screens (`>= 840dp`), edge-to-edge layout, `>= 48dp` touch targets, and font-scale previews up to `2.0x`.
- **Authentication & Partition Isolation (`006`)**:
  - Firebase Email/Password sign-in, registration, and password reset (`Forgot password?`), active session card, and offline sign-out warning showing unsynchronized pending count while safely preserving account data in its isolated Room partition.
  - Safe `FirebaseNotConfigured` fallback when `app/google-services.json` is not supplied—no login gate blocks offline local use.
- **Firestore Remote Store & Security Rules (`007`)**:
  - Owner-scoped documents under `users/{userId}/tasks/{taskId}` enforcing atomic `expectedRevision` checks, `operationId` idempotency, `(serverUpdatedAt, taskId)` composite cursor pagination, permanent remote tombstones (`allow delete: if false`), and strict rules in [`firestore.rules`](firestore.rules).
- **Offline Synchronization Engine (`008`)**:
  - Single-flight `TaskSyncEngine` (`Mutex` + active `CompletableDeferred` coalescing) shared by WorkManager (`@HiltWorker SyncWorker`, `NetworkType.CONNECTED`, 30s exponential backoff) and manual `"Sync now"` on `SyncStatusScreen`.
  - Push-then-pull synchronization with crash recovery (`IN_FLIGHT`), full-snapshot reconciliation (`requiresFullResync`), permanent local tombstones, atomic `task_conflicts` snapshot persistence (Room schema `v1 -> v2` with `MIGRATION_1_2`), and live sync summaries across `SyncStatusScreen`, `SettingsScreen`, and `DashboardScreen`.
  - Background WorkManager execution is explicitly documented as best-effort.
- **Conflict Resolution & Lifecycle Hardening (`009`, `010`)**:
  - Side-by-side comparison of all 5 user-editable fields (`title`, `description`, `priority`, `status`, `dueDate`) plus deletion state without silent auto-merging.
  - Offline-first explicit resolutions anchored to `remoteRecord.task.revision`: **Keep local**, **Accept remote**, **Manual resolve** (5-field validated editor), **Keep local deletion**, **Accept deletion**, and **Save as new task** (preserves the deleted original task ID permanently and creates a genuinely new task ID + `CREATE` outbox operation).
  - Coalesces edits/deletes cleanly across prior `FAILED` outbox entries and excludes SQLite databases from cloud Auto Backup / D2D transfer.
- **Feature `011` — Release Hardening & Distribution Readiness (`011`)**:
  - R8 minification, resource shrinking, release APK/AAB configuration, externalized signing, and release configuration analysis.
- **Feature `012` — Account Deletion & Remote Data Erasure (`012`)**:
  - Re-authenticated account deletion, owner-scoped remote data erasure, and local account-partition cleanup. `DeviceLocal` data and other accounts remain isolated.
- **Feature `013` — Static Analysis & CI Workflow Tooling (`013`)**:
  - CI workflow contract tests and Node.js 24 tooling for Firestore rules verification. Detekt remains deferred due to stable Kotlin compatibility.
- **Feature `014` — Firebase App Check & Push-Triggered Sync (`014`)**:
  - Debug/release App Check configuration and FCM silent push signals that can wake the existing sync flow. Backend Cloud Functions deployment is optional and required for sending these signals.

---

## Screenshots

| Dashboard | Task List | Task Detail |
|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![Task List](docs/screenshots/tasks.png) | ![Task Detail](docs/screenshots/task-detail.png) |

| Settings | Account | Sync Status | Conflict Resolution |
|---|---|---|---|
| ![Settings](docs/screenshots/settings.png) | ![Account](docs/screenshots/account.png) | ![Sync Status](docs/screenshots/sync-status.png) | ![Conflict Resolution](docs/screenshots/conflict-resolution.png) |

---

## Technology Stack

| Layer / Tool | Choice & Version (`gradle/libs.versions.toml`) |
|---|---|
| Language & Toolchain | Kotlin `2.3.20` (JVM 17), `minSdk 28`, `compileSdk 37`, `targetSdk 37` |
| UI | Jetpack Compose BOM `2026.03.01` + Material 3 |
| Navigation | **Navigation 3** (`androidx.navigation3` `1.2.2`, `@Serializable NavKey` + assisted Hilt ViewModels) |
| Architecture | MVVM + Clean Architecture (`presentation -> domain <- data`), pure-Kotlin `domain` |
| DI | Hilt `2.61` + `androidx.hilt:hilt-work` `1.4.0` (KSP `2.3.15`, zero kapt) |
| Local Persistence | Room `2.8.5` (`FieldOpsDatabase` v2, exported schemas `1.json` & `2.json`, `MIGRATION_1_2`) |
| Background Work | WorkManager `2.12.0` (`ExistingWorkPolicy.KEEP`, `NetworkType.CONNECTED`) |
| Backend | Firebase BoM `35.3.0` (`firebase-auth`, `firebase-firestore`, `firebase-appcheck-playintegrity`, `firebase-messaging`, non-`-ktx`; `firebase-appcheck-debug` in `debugImplementation`) |
| Formatting & Testing | Spotless `8.12.0`, JUnit 5 `5.14.1`, Coroutines Test `1.11.0`, Turbine `1.2.1`, Compose UI Test, AndroidX `work-testing`, `room-testing` |

---

## Architecture & Package Structure

```text
app/src/main/kotlin/com/harid/fieldopslite/
  core/
    common/        # AppOutcome, TimeProvider, IdGenerator
    database/      # FieldOpsDatabase (v2), DatabaseMigrations (MIGRATION_1_2), RoomTypeConverters
    designsystem/  # Cobalt-Blue Theme, Color tokens, Dimens, FieldOpsTopAppBar/Card/Selector
    dispatchers/   # DispatcherProvider abstraction
    firebase/      # FirebaseAppCheckCoordinator + debug/release AppCheck provider bindings
  feature/
    auth/          # domain (AuthSession, use cases) / data (FirebaseAuthDataSource, SessionOwnerScopeProvider) / presentation (AccountScreen)
    settings/      # domain (GetAppInfoUseCase) / data / presentation (SettingsScreen)
    sync/          # domain (SyncModels, ConflictDiffCalculator, use cases) / data (TaskSyncEngine, SyncWorker, RoomSyncLocalStore, ConflictResolutionPlanner) / presentation (SyncStatusScreen, ConflictResolutionScreen)
    task/          # domain (Task, TaskValidator, TaskQueryEvaluator, use cases) / data (Room DAOs, OutboxReconciler, FirestoreTaskRemoteDataSource) / presentation (Dashboard, List, Detail, Form)
    home/          # UnavailableDestinationScreen fallback
  navigation/      # NavKey routes, AppNavigator, MainNavigation, TopLevelNavigationShell
```

### Data & Synchronization Design

- **Room Schema (`version = 2`)**:
  - `tasks`: partitioned by `owner_key` (`"local"` or `"account:<uid>"`) with permanent `deleted_at_epoch_ms` tombstones and `revision`.
  - `pending_changes`: durable FIFO (`sequence_number ASC`) outbox per `owner_key` storing stable `operation_id`, `base_revision`, and `PENDING`/`IN_FLIGHT`/`FAILED` status (`OutboxReconciler` collapses `CREATE+UPDATE`, `UPDATE+DELETE`, and `FAILED` retries cleanly).
  - `sync_metadata`: per-account opaque cursor `(serverUpdatedAt, taskId)`, `last_successful_sync_epoch_ms`, `last_sync_status`, and `last_sync_error`.
  - `task_conflicts`: unique `(owner_key, task_id)` conflict snapshots preserving complete local and remote task states + revisions.
- **Sync & Conflict Pipeline**:
  1. Only active `OwnerScope.Account` partitions sync; `OwnerScope.DeviceLocal` stays local-only forever.
  2. `TaskSyncEngine` guards concurrency with a `Mutex` + active `CompletableDeferred` so rapid `"Sync now"` taps and `SyncWorker` runs coalesce into a single active pass.
  3. Pending operations push sequentially with `operationId` idempotency and `expectedRevision` optimistic concurrency.
  4. Pull uses composite `(serverUpdatedAt, taskId)` pagination so identical timestamps never drop records, falling back to full snapshot reconciliation when `requiresFullResync` is flagged—while honoring permanent local tombstones and never overwriting unsynchronized local edits.
  5. Conflicts (push `Conflict` or overlapping pull/remote tombstone) write into `task_conflicts` for explicit resolution in `ConflictResolutionScreen`.

---

## Setup & Build Verification

### Clean Checkout Build (No Firebase Secrets Required)

1. Clone the repository and open or build with JDK 17+ (CI uses JDK 21 targeting JVM 17 bytecode) and Android SDK `compileSdk = 37`.
2. `app/google-services.json` is gitignored and intentionally omitted from version control. Without it, `com.google.gms.google-services` is skipped cleanly in [`app/build.gradle.kts`](app/build.gradle.kts), and Account/Sync screens gracefully expose offline local mode (`FirebaseNotConfigured` fallback).
3. *(Optional)* To enable real Firebase Auth & Firestore locally, create a Firebase project with Email/Password auth + Firestore, deploy [`firestore.rules`](firestore.rules) and [`firestore.indexes.json`](firestore.indexes.json), register Android package `com.harid.fieldopslite`, and place your `google-services.json` inside `app/` (never commit it).

### Executed Quality Gates & Observed Results

| Check / Command | Status | Scope / Result |
|---|---|---|
| `.\gradlew.bat assembleDebug` | **Passed** | Builds debug APK cleanly |
| `.\gradlew.bat assembleRelease` & `bundleRelease` | **Passed** | Builds R8-shrunk (`optimization { enable = true }`, `94.01%` optimization / `94.25%` shrinking) release APK & AAB + `mapping.txt`, with optional externalized signing (`FIELDOPS_KEYSTORE_*` / `keystore.properties`) |
| `.\gradlew.bat :app:analyzeReleaseR8Config` (`r8-analyzer`) | **Passed** | **94.20% Optimization, 94.44% Obfuscation, 94.43% Shrinking** (`0` global disables, `0` blanket app wildcards) |
| `.\gradlew.bat testDebugUnitTest` | **Passed** | **173 tests passed, 0 failures** (`HandlePushSyncSignalUseCaseTest`, `PushSyncPayloadParserTest`, `FirebaseAppCheckCoordinatorTest`, `CiWorkflowToolingTest`, `DeleteAccountUseCaseTest`, `ReleaseDistributionConfigTest`, `TaskSyncEngineTest`, `SyncConflictLifecycleIntegrationTest`, `OfflineConflictResolutionRepositoryTest`, `ConflictDiffCalculatorTest`, `OutboxReconcilerTest`, `FirestoreTaskRepositoryTest`, ViewModels, Navigator) |
| `.\gradlew.bat lintDebug` | **Passed** | `0` errors (`abortOnError = true`) |
| `.\gradlew.bat spotlessCheck` | **Passed** | Kotlin & Gradle Kotlin DSL formatting clean |
| `.\gradlew.bat connectedDebugAndroidTest` | **Passed** | **59 tests passed, 0 failures, 0 skipped** on `Medium_Phone_API_37.0` (Room `MIGRATION_1_2`, `RoomSyncLocalStoreConflictTest`, `AccountIsolationIntegrationTest`, `SyncWorkerTest`, Compose screens, `MainNavigationTest`) |
| `android analyze` (Debug & Shrunk Release APK) | **Passed** | Manifest hygiene, `9` merged permissions (with FCM `POST_NOTIFICATIONS` / `c2dm.RECEIVE`), `R8 Enabled=true`, `Full Mode=true`, `89.32%` Dex obfuscation (`5.31 MB` uncompressed Dex) |
| Shrunk Release APK Emulator Check | **Passed** | Ephemerally signed R8 release APK verified on `emulator-5554`: Dashboard, Create Task persistence, Tasks, Settings, Account, Sync Status, `0` `AndroidRuntime` errors |
| `firebase emulators:exec --only firestore --project demo-fieldops-lite "npm --prefix tests/firestore-rules test"` | **Passed** | **6 tests passed, 0 failures** (`firestore.rules` owner isolation, immutability, monotonic revisions, tombstone-only delete + owner-gated account-deletion erasure, composite pagination via Node `v26.15.1` + Firebase CLI `16.0.1`) |
| `./gradlew detekt` | **Deferred** | Detekt 1.x (`1.23.8`) lacks Kotlin `2.3.20` support and 2.x is still alpha (`2.0.0-alpha.8`); deferred under [`AGENTS.md`](AGENTS.md) §4 stable-only policy |

Full requirement traceability mapping core v1.0 Features `001`–`009` (`FR`s and `SC`s) to test suites is maintained in [`specs/010-testing-hardening-release/verification-matrix.md`](specs/010-testing-hardening-release/verification-matrix.md). Features `011`–`014` maintain their own specifications, plans, quickstarts, and task records under [`specs/`](specs/README.md).
GitHub Actions CI runs `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest` on API 35 `aosp_atd`, and `firestore-rules` (`tests/firestore-rules/firestore.rules.test.mjs` against the Firestore Emulator) for every push and PR to `main` (see [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml)).

---

## Known Limitations & Explicit Exclusions

- **Best-effort background sync**: WorkManager runs under `NetworkType.CONNECTED` constraints with exponential backoff and does not guarantee immediate delivery when offline or under OS battery restrictions.
- **Optional externalized release signing**: R8 code/resource optimization (`optimization { enable = true }`) and `bundleRelease` are active by default; release signing reads untracked local `keystore.properties` or `FIELDOPS_KEYSTORE_*` environment/CI secrets (unsigned when absent so clean checkouts stay secret-free — see [`specs/011-release-r8-distribution/quickstart.md`](specs/011-release-r8-distribution/quickstart.md)).
- **In-app account deletion & Play Console requirements**: Authenticated users can permanently delete their account and cloud/local account data after current-password re-authentication (`Feature 012`, leaving `DeviceLocal` and other accounts untouched); public Play Console distribution still requires submitting reviewer demo credentials, a web account deletion URL, and Data Safety declarations (`Email address`, `User IDs`).
- **No silent field auto-merge or team collaboration**: All detected task conflicts require explicit user selection; shared team workspaces and task comments are out of scope (silent FCM sync wakeups in `Feature 014` require optional backend Cloud Functions trigger deployment per [`specs/014-appcheck-push-sync/quickstart.md`](specs/014-appcheck-push-sync/quickstart.md)).
- **No `detekt` configured yet**: Deferred as noted above.

---

## Documentation & License

- [Specification Backlog](specs/README.md)
- [Branching and CI Workflow](docs/branching-strategy.md)
- [Core v1.0 Feature 001–009 Verification Matrix](specs/010-testing-hardening-release/verification-matrix.md)
- [License](LICENSE) (MIT License)
