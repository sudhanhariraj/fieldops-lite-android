---

description: "Actionable TDD tasks for Feature 006 — Authentication and Account Management"
---

# Tasks: Authentication and Account Management

**Input**: Design documents from `specs/006-authentication/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11. Every domain, data, ViewModel, Compose UI, and cross-account isolation change MUST begin with failing Red tests named with `FR-xxx` / `USx`.

## Phase 1: Setup & Approved Dependencies

**Purpose**: Configure `.gitignore` secret protection and add official stable Firebase Auth BoM + coroutine `.await()` bridge dependencies (`FR-003`, `FR-009`, `FR-011`).

- [x] T001 Add `google-services.json` and `**/google-services.json` exclusions to `.gitignore` (`FR-003`)
- [x] T002 Add official stable `firebaseBom = "35.3.0"`, `firebase-bom`, `firebase-auth`, and `kotlinx-coroutines-play-services` (`1.11.0`, matching `coroutines`) in `gradle/libs.versions.toml` and wire dependencies in `app/build.gradle.kts` (`FR-001`, `FR-009`)
- [x] T003 [P] Add authentication, validation, password-reset, pending-changes sign-out warning, session-expired, and missing-Firebase-config strings + accessibility labels in `app/src/main/res/values/strings.xml` (`FR-012`)

---

## Phase 2: Pure-Kotlin Domain Models, Validation & Use Cases (`US1`, `US2`, `FR-001`, `FR-002`)

**Purpose**: Define pure-Kotlin authentication entities, client-side validation rules, repository contract, and single-responsibility use cases (`AccountIdentity`, `AuthSession`, `AuthError`).

### Tests for Domain Layer (Red First)

- [x] T004 [P] **Red/Test** (`FR-002`, `US1`): Add pure-Kotlin validation tests covering valid/invalid emails, blank/weak passwords, registration confirmation mismatch, password-reset email trimming/validation, and blank UID checks (`AuthValidator` per `data-model.md`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/domain/validation/AuthValidatorTest.kt`
- [x] T005 [P] **Red/Test** (`FR-001`, `FR-002`, `FR-005`, `US1`, `US2`): Add `FakeAuthRepository.kt` and use-case tests verifying `SignInWithEmailUseCase`, `RegisterWithEmailUseCase`, `SendPasswordResetEmailUseCase` (including invalid email & error propagation), `SignOutUseCase` (offline support), `ObserveAuthSessionUseCase`, `GetAuthConfigurationStatusUseCase`, and `RefreshAuthSessionUseCase` in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/domain/usecase/AuthUseCasesTest.kt`

### Implementation for Domain Layer

- [x] T006 **Green/Implement** (`FR-001`, `FR-002`): Create pure-Kotlin models `AccountIdentity` (`AccountIdentity.userId`, `AccountIdentity.email`, `AccountIdentity.displayName`), `AuthSession`, and `AuthError` per `data-model.md` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/domain/model/`
- [x] T007 **Green/Implement** (`FR-002`, `US1`): Implement `AuthValidator` (`validateEmail`, `validateSignIn`, `validateRegistration`, `validateAccountIdentity` per `data-model.md`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/domain/validation/AuthValidator.kt`
- [x] T008 **Green/Implement** (`FR-001`, `FR-009`): Define `AuthRepository` interface per `data-model.md` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/domain/repository/AuthRepository.kt` and implement pure-Kotlin single-action use cases in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/domain/usecase/`

---

## Phase 3: Data Layer, Firebase Fallback, Session Isolation & DI (`US1`, `US2`, `US3`, `FR-005`–`FR-011`)

**Purpose**: Implement Firebase Auth data source with unconfigured-project safe fallback, exception-to-domain error mapping, offline-safe logout, dynamic `OwnerScopeProvider`, and cross-account isolation verification.

### Tests for Data Layer & Account Isolation (Red First)

- [x] T009 [P] [US1] **Red/Test** (`FR-009`, `FR-011`, `SC-001`, `SC-004`): Add tests verifying `AuthErrorMapper` maps Firebase exceptions (invalid credentials, weak password, email in use, invalid/unknown password-reset email, too many requests, network error, token expired/requires recent login) to `AuthError` without exposing raw Firebase exceptions in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/data/AuthErrorMapperTest.kt`
- [x] T010 [P] [US1] [US2] **Red/Test** (`FR-001`, `FR-005`, `FR-007`, `FR-011`, `SC-003`): Add unit tests with fake `AuthRemoteDataSource` verifying missing Firebase configuration fallback (`isFirebaseConfigured == false` -> emits `Unauthenticated`, auth calls return `AuthError.FirebaseNotConfigured` without throwing, sign-out succeeds cleanly), offline logout, and `SessionExpired` handling in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/data/FirebaseAuthRepositoryTest.kt`
- [x] T011 [P] [US3] **Red/Test** (`FR-006`, `FR-008`, `SC-002`): Add unit tests verifying `SessionOwnerScopeProvider` maps `Authenticated(uid)` -> `OwnerScope.Account(uid)` and `Unauthenticated` / `SessionExpired` / `Loading` -> `OwnerScope.DeviceLocal` cleanly in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/data/SessionOwnerScopeProviderTest.kt`
- [x] T012 [P] [US2] [US3] **Red/Test** (`FR-006`, `FR-007`, `FR-008`, `SC-002`): Add Room integration test `AccountIsolationIntegrationTest` verifying full lifecycle `DeviceLocal -> Sign in A (create task & pending outbox) -> Sign out offline -> DeviceLocal (retains only DeviceLocal tasks, 0 Account A data) -> Sign in B (0 Account A/DeviceLocal data) -> Sign out B -> Sign in A (Account A task & pending outbox 100% retained)` in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/auth/data/AccountIsolationIntegrationTest.kt`

### Implementation for Data Layer & DI

- [x] T013 [US1] Implement `AuthErrorMapper` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/mapper/AuthErrorMapper.kt` and `AuthRemoteDataSource` interface in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/datasource/AuthRemoteDataSource.kt`
- [x] T014 [US1] [US2] Implement `FirebaseAuthRemoteDataSource` (safe `FirebaseApp.getApps(context)` check -> unconfigured fallback; `callbackFlow` `AuthStateListener` + `.await()`; offline `signOut()`; password-reset task; reload expiration detection) in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/datasource/FirebaseAuthRemoteDataSource.kt` and `FirebaseAuthRepository` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/repository/FirebaseAuthRepository.kt`
- [x] T015 [US3] Implement `SessionOwnerScopeProvider` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/scope/SessionOwnerScopeProvider.kt`, create `AuthModule` in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/di/AuthModule.kt`, and update `app/src/main/kotlin/com/harid/fieldopslite/feature/task/di/TaskModule.kt` to delegate `OwnerScopeProvider` to `AuthModule`

---

## Phase 4: Account Presentation, Settings Status & Navigation (`US1`, `US2`, `US4`, `FR-004`, `FR-012`)

**Purpose**: Replace `AccountPlaceholderScreen` with a full Material 3 `AccountScreen`, surface live account status in `SettingsScreen`, and wire `AccountKey` in Navigation 3 while preserving offline-first launch in `DeviceLocal`.

### Tests for Presentation & Navigation (Red First)

- [x] T016 [P] [US1] [US2] **Red/Test** (`FR-001`, `FR-002`, `FR-005`, `FR-007`, `FR-011`, `SC-001`): Add `AuthErrorUiMapperTest` and `AccountViewModelTest` covering sign-in, register, client validation errors, password-reset success & errors, `FirebaseNotConfigured` fallback, `SessionExpired` prompt, and offline sign-out (`pendingChangeCount == 0` immediate sign-out vs. `pendingChangeCount > 0` confirmation warning dialog + cancel vs. confirm retention) in `app/src/test/kotlin/com/harid/fieldopslite/feature/auth/presentation/AccountViewModelTest.kt`
- [x] T017 [P] [US4] **Red/Test** (`FR-004`, `FR-012`): Update `app/src/test/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsViewModelTest.kt` and `app/src/test/kotlin/com/harid/fieldopslite/navigation/AppNavigatorTest.kt` to verify live `AccountStatusUi` in Settings (`SIGNED_OUT_LOCAL`, `SIGNED_IN`, `SESSION_EXPIRED`, `UNCONFIGURED`) and `AccountKey` navigation
- [x] T018 [P] [US1] [US2] [US4] **Red/Test** (`FR-001`–`FR-007`, `FR-012`): Create `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/auth/presentation/AccountScreenTest.kt` and update `SettingsScreenTest.kt` + `PlaceholderScreensTest.kt` covering Sign In / Register segmented toggle, borderless tonal fields, Forgot Password dialog, unconfigured notice, pending-changes logout warning dialog, dark mode, `2.0f` font scale, and expanded layout

### Implementation for Presentation, Settings & Navigation

- [x] T019 [US1] [US2] Implement `AuthErrorUiMapper.kt`, `AccountContract.kt` per `data-model.md`, and `AccountViewModel.kt` (consuming `ObserveAuthSessionUseCase`, `GetAuthConfigurationStatusUseCase`, `SignInWithEmailUseCase`, `RegisterWithEmailUseCase`, `SendPasswordResetEmailUseCase`, `SignOutUseCase`, `GetActiveOwnerScopeUseCase`, `ObservePendingChangesUseCase`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/presentation/`
- [x] T020 [US1] [US2] [US4] Implement revamped Material 3 `AccountScreen.kt` (using `FieldOpsTopAppBar`, `FieldOpsSectionCard`, `FieldOpsSegmentedSelector`, soft borderless tonal `TextField`s, `"Forgot password?"` reset dialog, session card with pending-change count & offline sign-out confirmation dialog, `imePadding()`, light/dark/large-font/expanded previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/auth/presentation/AccountScreen.kt`
- [x] T021 [US4] Update `SettingsContract.kt`, `SettingsViewModel.kt`, and `SettingsScreen.kt` to observe live `AuthSession` + configuration status and remove `"Unavailable"` placeholder status from Account (`app/src/main/kotlin/com/harid/fieldopslite/feature/settings/presentation/`)
- [x] T022 [US4] Replace `AccountPlaceholderKey` with `AccountKey` in `NavigationKeys.kt`, wire `AccountRoute` in `MainNavigation.kt`, remove `AccountPlaceholderScreen.kt`, and verify no login gate blocks offline-first `DeviceLocal` launch

---

## Phase 5: End-to-End Navigation Verification, Tracker Update & Phase 4 Gates

**Purpose**: Verify full app launch (`DeviceLocal` without `google-services.json`), Settings -> Account flow, cross-screen behavior, Clean Architecture / Android skill audits, Gradle quality gates, emulator UI suite, and `specs/README.md` update ahead of single commit & PR.

- [x] T023 **Red/Green E2E** (`FR-004`, `FR-011`, `SC-003`): Update `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt` to verify unauthenticated offline-first launch (`DeviceLocal`), Settings Account status, Account screen Sign In / Register / Forgot Password / unconfigured state, back navigation, and offline Task CRUD without `google-services.json`
- [x] T024 Run `/speckit-analyze` consistency check, Clean Architecture boundary audit (verify 0 Firebase imports in `domain/` & `presentation/`), `navigation-3` / `adaptive` / `edge-to-edge` / `jetpack-compose-performance` reviews, `android studio` / `android analyze` / `android preview`, all Gradle gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`), and full `connectedDebugAndroidTest` + live emulator walkthrough
- [x] T025 Update `specs/README.md` on `feature/006-authentication` marking Feature `006` `Done (PR Open)` with verified task/test counts per `android-speckit-autopilot` before creating the single feature commit and opening the PR targeting `main`

---

## Dependencies & Execution Order

- **Phase 1 (Setup)** -> **Phase 2 (Domain)** -> **Phase 3 (Data, Firebase Fallback & Isolation Tests)** -> **Phase 4 (Account & Settings UI / Nav3)** -> **Phase 5 (E2E, Audits, Tracker & PR)**.
- **Strict TDD Rule**: No implementation task (`T006`–`T008`, `T013`–`T015`, `T019`–`T022`) begins until its corresponding Red test task (`T004`–`T005`, `T009`–`T012`, `T016`–`T018`) is written and observed failing for the right reason.
