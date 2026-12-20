# Implementation Plan: Authentication and Account Management

**Branch**: `feature/006-authentication` | **Date**: 2026-12-20 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/006-authentication/spec.md](spec.md)

## Summary

Implement Firebase email/password authentication (registration, sign-in, `"Forgot password?"` reset email, reactive session observation, restart restoration, expiration detection, and offline-safe sign-out) inside a new `feature/auth/` Clean Architecture package, connect `OwnerScopeProvider` dynamically to the active session so `DeviceLocal` and every `OwnerScope.Account` remain strictly isolated without deleting data on logout, and replace `AccountPlaceholderScreen` and Settings' unavailable account entry with functional Material 3 screens built on Feature `004`–`005` tokens — while remaining 100% buildable, testable, and runnable without `app/google-services.json`.

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**:
- Existing approved stack: Compose Material 3 (`Compose BOM 2026.03.01`), Navigation 3 (`1.2.2`), Hilt (`2.61` with KSP), Room (`2.8.5`), Coroutines/Flow (`1.11.0`)
- Approved additions in `gradle/libs.versions.toml`:
  - `com.google.firebase:firebase-bom:35.3.0` + `com.google.firebase:firebase-auth` (main non-`-ktx` module per `AGENTS.md` §10)
  - `org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0` (matching `coroutines = "1.11.0"` so one-shot Firebase `Task`s use `.await()` per `AGENTS.md` §8)
- Explicitly NOT added: Google Sign-In, Credential Manager, `com.google.gms.google-services` plugin (deferred until `google-services.json` is configured locally)
**Storage**: Existing local Room database (zero schema changes; Feature `002` `ownerId` partition columns already store isolated `DeviceLocal` vs. `Account(uid)` rows + outbox)
**Testing**: JUnit 5 + `kotlinx-coroutines-test` + Turbine (unit tests, pure fakes for `AuthRemoteDataSource`/`AuthRepository`, in-memory/Room cross-account isolation instrumented test); JUnit 4 + `createAndroidComposeRule` (UI & Navigation 3 tests)
**Target Platform**: Android (`minSdk 28`, `compileSdk 37`, `targetSdk 37`)
**Project Type**: Single `:app` Android module packaged by feature
**Constraints**: Pure Kotlin `domain`, ViewModels call use cases only, zero `FirebaseAuthException` or Firebase SDK types outside `feature/auth/data/`, zero `google-services.json` committed (`.gitignore` updated), `>= 48dp` touch targets, `imePadding()`, light/dark/large-font/expanded previews, `spotlessCheck` + `lintDebug` clean

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Complies fully — official Firebase BoM `35.3.0` + main `firebase-auth` artifact (no `-ktx`), `callbackFlow` + `awaitClose` and `.await()`, KSP Hilt bindings, Navigation 3 routes, MVVM + Clean Architecture.
- **II. Test-First (NON-NEGOTIABLE)**: Enforced — every validator, repository, error mapper, scope switcher, ViewModel, Compose screen, and cross-account isolation flow has Red failing tests written before implementation.
- **III. Clean Architecture Boundaries**: `feature/auth/domain/` is pure Kotlin (only `javax.inject.Inject`). `feature/auth/presentation/` depends only on `domain` use cases (plus `ObservePendingChangesUseCase` from `feature/task/domain/`). `FirebaseAuth` / `FirebaseApp` / `FirebaseAuthException` exist strictly in `feature/auth/data/`.
- **IV. Spec-Driven Scope**: Strictly implements `FR-001`–`FR-012` and `US1`–`US4`. Excludes OAuth providers, Google Sign-In, login gate on launch, and account deletion.
- **V. Verified Dependencies**: User explicitly approved `firebase-bom:35.3.0` + `firebase-auth` (+ Play Services coroutine `.await()` bridge matching existing `1.11.0` coroutines) verified from official Firebase release notes.
- **VI. Complete Features**: Covers Loading, Signed-Out (`Sign in` / `Register` / `Forgot password?`), Signed-In (`Session summary` / `Pending changes` / `Sign out` confirmation), Session-Expired, Firebase-Unconfigured fallback, dark/light themes, `1.5f`–`2.0f` font scale, and compact/expanded layouts.
- **VII. Simplicity**: Reuses Feature `002` `ObservePendingChangesUseCase` + Room partition schema and Feature `004`–`005` `FieldOpsSectionCard` / `FieldOpsSegmentedSelector` / tonal input styling.

## Security Rules & App Check Note (`AGENTS.md` §10)

When connecting a Firebase project (`app/google-services.json` added locally and gitignored) ahead of Feature `007` remote sync:
- Enable **Email/Password** sign-in and **Email Enumeration Protection** in Firebase Authentication Console.
- Enforce Firebase **App Check** and strict user-scoped **Firestore Security Rules** (`request.auth != null && request.auth.uid == ownerId`) in Feature `007` before enabling remote reads/writes.

## Project Structure

### Documentation (this feature)

```text
specs/006-authentication/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── checklists/
│   └── requirements.md
└── tasks.md
```

### Source Code & Tests

- **Config & Dependencies**:
  - `.gitignore` (ignore `google-services.json`, `**/google-services.json`)
  - `gradle/libs.versions.toml` (`firebaseBom = "35.3.0"`, `firebase-bom`, `firebase-auth`, `kotlinx-coroutines-play-services`)
  - `app/build.gradle.kts`
- **Auth Domain (`app/src/main/kotlin/com/harid/fieldopslite/feature/auth/domain/`)**:
  - `model/AccountIdentity.kt`, `model/AuthSession.kt`, `model/AuthError.kt`
  - `validation/AuthValidator.kt`
  - `repository/AuthRepository.kt`
  - `usecase/ObserveAuthSessionUseCase.kt`
  - `usecase/GetAuthConfigurationStatusUseCase.kt`
  - `usecase/SignInWithEmailUseCase.kt`
  - `usecase/RegisterWithEmailUseCase.kt`
  - `usecase/SendPasswordResetEmailUseCase.kt`
  - `usecase/SignOutUseCase.kt`
  - `usecase/RefreshAuthSessionUseCase.kt`
- **Auth Data & DI (`app/src/main/kotlin/com/harid/fieldopslite/feature/auth/data/`, `di/`)**:
  - `datasource/AuthRemoteDataSource.kt`
  - `datasource/FirebaseAuthRemoteDataSource.kt` (safe `FirebaseApp.getApps(context)` check -> `FirebaseNotConfigured` fallback; `callbackFlow` listener; `.await()` tasks; offline-capable `signOut()`)
  - `mapper/AuthErrorMapper.kt`
  - `repository/FirebaseAuthRepository.kt`
  - `scope/SessionOwnerScopeProvider.kt` (`@Binds OwnerScopeProvider`)
  - `di/AuthModule.kt`
  - Update `feature/task/di/TaskModule.kt` (remove static `DeviceLocalOwnerScopeProvider` binding in favor of `AuthModule`'s `SessionOwnerScopeProvider`)
- **Auth Presentation & Mapper (`app/src/main/kotlin/com/harid/fieldopslite/feature/auth/presentation/`)**:
  - `mapper/AuthErrorUiMapper.kt` (maps `AuthError` -> `UiText` resource strings)
  - `AccountContract.kt`
  - `AccountViewModel.kt`
  - `AccountScreen.kt` (uses Feature `004`–`005` Cobalt-Blue design tokens, `FieldOpsTopAppBar`, `FieldOpsSectionCard`, `FieldOpsSegmentedSelector`, borderless tonal inputs, password reset dialog, pending-change sign-out confirmation dialog)
- **Settings & Navigation Updates**:
  - `feature/settings/presentation/{SettingsContract, SettingsViewModel, SettingsScreen}.kt` (replace placeholder badge on Account with live `AccountStatusUi`)
  - `navigation/NavigationKeys.kt` (replace `AccountPlaceholderKey` with `AccountKey`)
  - `navigation/MainNavigation.kt` (wire `AccountRoute` under `AccountKey`; remove `AccountPlaceholderScreen.kt`)
  - `app/src/main/res/values/strings.xml` (all auth labels, validation errors, reset copy, pending-changes logout warning, session-expired & unconfigured notices)
- **Tests (`app/src/test/` & `app/src/androidTest/`)**:
  - Unit (`test/`):
    - `feature/auth/domain/FakeAuthRepository.kt`
    - `feature/auth/domain/validation/AuthValidatorTest.kt`
    - `feature/auth/domain/usecase/AuthUseCasesTest.kt`
    - `feature/auth/data/AuthErrorMapperTest.kt`
    - `feature/auth/data/FirebaseAuthRepositoryTest.kt` (with fake `AuthRemoteDataSource` covering missing-config fallback, offline logout, session expiration)
    - `feature/auth/data/SessionOwnerScopeProviderTest.kt` (verifies partition switch + isolation invariance across `DeviceLocal`, Account A, Sign-Out, Account B)
    - `feature/auth/presentation/AccountViewModelTest.kt` (sign-in, register, reset error handling, offline sign-out warning when pendingChanges > 0, storage/config failure)
    - Update `feature/settings/presentation/SettingsViewModelTest.kt`, `navigation/AppNavigatorTest.kt`
  - Instrumented / UI (`androidTest/`):
    - `feature/auth/data/AccountIsolationIntegrationTest.kt` (Room `FieldOpsDatabase` + `RoomTaskRepository` + `RoomTaskOutboxRepository` + `SessionOwnerScopeProvider`: verifies `A -> Sign out -> DeviceLocal -> B -> Sign out -> A` zero leakage & 100% retention!)
    - `feature/auth/presentation/AccountScreenTest.kt` (Light/Dark/`2.0f`/Expanded, unconfigured banner, sign-in/register switch, reset password dialog, pending-changes logout warning dialog, expired session banner)
    - Update `feature/settings/presentation/SettingsScreenTest.kt`, `feature/home/presentation/PlaceholderScreensTest.kt`, `navigation/MainNavigationTest.kt` (verify Account navigation end-to-end)

## Complexity Tracking

No Constitution or `AGENTS.md` exceptions required.
