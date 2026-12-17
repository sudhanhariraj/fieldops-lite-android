---
description: "TDD task list for 001-android-foundation"
---

# Tasks: Android Application Foundation

**Input**: Design documents from `specs/001-android-foundation/`
**Prerequisites**: `spec.md` (clarified), `plan.md`

**Tests**: Mandatory per Constitution Principle II (Test-First). Every implementation task is immediately preceded by its failing test task and maps to requirement/story IDs (`FR-*`, `US*`, `SC-*`).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story / requirement traceability (`US1`, `US2`, `US3`, `FR-*`)

---

## Phase 1: Domain & Core Outcomes (Pure Kotlin)

**Purpose**: Define pure-Kotlin outcome, destination, error, repository interface, and use cases (`FR-001`, `FR-002`, `FR-004`, `FR-006`).

- [x] T001 [US1][US3] Write failing JUnit 5 unit tests for `GetHomeDestinationsUseCase` (`FR-001`, `FR-002`) and `LoadDestinationUseCase` (`FR-004`, `FR-006`) using a fake `DestinationRepository` in `app/src/test/kotlin/com/harid/fieldopslite/feature/home/domain/GetHomeDestinationsUseCaseTest.kt` and `app/src/test/kotlin/com/harid/fieldopslite/feature/home/domain/LoadDestinationUseCaseTest.kt`
- [x] T002 [US1][US3] Implement pure-Kotlin `AppOutcome` in `app/src/main/kotlin/com/harid/fieldopslite/core/common/AppOutcome.kt` and `FoundationDestination`, `FoundationError`, `DestinationRepository`, `GetHomeDestinationsUseCase`, `LoadDestinationUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/home/domain/` (`FR-001`, `FR-002`, `FR-004`, `FR-006`)

---

## Phase 2: Data & Hilt DI

**Purpose**: Implement in-memory destination repository and Hilt bindings (`FR-002`, `FR-006`).

- [x] T003 [US1][US3] Write failing JUnit 5 unit tests for `DefaultDestinationRepository` returning all three destinations and safe `AppOutcome` results (`FR-002`, `FR-006`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/home/data/DefaultDestinationRepositoryTest.kt`
- [x] T004 [US1][US3] Implement `DefaultDestinationRepository` in `app/src/main/kotlin/com/harid/fieldopslite/feature/home/data/DefaultDestinationRepository.kt` and `HomeModule` (`@Binds DestinationRepository`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/home/di/HomeModule.kt` (`FR-002`, `FR-006`)

---

## Phase 3: Navigation State & Keys (Presentation-Independent)

**Purpose**: Separate Navigation 3 route keys and back-stack mutation logic from composables (`FR-002`, `FR-004`, `US1`, `US3`).

- [x] T005 [US1][US3] Write failing JUnit 5 unit tests for `AppNavigator` covering forward navigation, duplicate-entry prevention on repeated navigation/retry, back navigation, and `returnToHome()` (`FR-002`, `FR-004`, `US1`, `US3`, `SC-002`) in `app/src/test/kotlin/com/harid/fieldopslite/navigation/AppNavigatorTest.kt`
- [x] T006 [US1][US3] Add `TasksPlaceholderKey`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey` to `app/src/main/kotlin/com/harid/fieldopslite/navigation/NavigationKeys.kt` and implement `AppNavigator` in `app/src/main/kotlin/com/harid/fieldopslite/navigation/AppNavigator.kt` (`FR-002`, `FR-004`, `US1`, `US3`)

---

## Phase 4: Presentation ViewModels (State, Events, Effects & Recovery)

**Purpose**: Implement `HomeViewModel` and `PlaceholderDestinationViewModel` backed by domain use cases (`FR-001`, `FR-002`, `FR-004`, `FR-006`, `US1`, `US3`).

- [x] T007 [US1] Write failing Turbine unit tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/home/presentation/HomeViewModelTest.kt` covering `Loading`, `Content` (readiness + 3 destinations), `Empty`, `Error`, `Refresh`, `Retry`, and `OpenDestination` navigation effect (`FR-001`, `FR-002`, `FR-006`, `US1`)
- [x] T008 [US1] Update `HomeUiState.kt`, `HomeUiEvent.kt`, add `HomeEffect.kt`, and update `HomeViewModel.kt` under `app/src/main/kotlin/com/harid/fieldopslite/feature/home/presentation/` (`FR-001`, `FR-002`, `FR-006`, `US1`)
- [x] T009 [US3] Write failing Turbine unit tests in `app/src/test/kotlin/com/harid/fieldopslite/feature/home/presentation/PlaceholderDestinationViewModelTest.kt` covering `Loading`, `Content`, `Unavailable` outcome mapping, in-place `Retry` without navigation side effects, `NavigateBack`, and `ReturnToHome` effects (`FR-002`, `FR-004`, `FR-006`, `US3`, `SC-004`)
- [x] T010 [US3] Implement `PlaceholderDestinationUiState.kt`, `PlaceholderDestinationUiEvent.kt`, `PlaceholderDestinationEffect.kt`, and assisted-injected `PlaceholderDestinationViewModel.kt` under `app/src/main/kotlin/com/harid/fieldopslite/feature/home/presentation/` (`FR-002`, `FR-004`, `FR-006`, `US3`)

---

## Phase 5: UI Screens, Adaptive Layouts & Navigation Host

**Purpose**: Build accessible, adaptive Compose screens with light/dark/large-font previews and wire `MainNavigation` (`FR-001`–`FR-005`, `US1`, `US2`, `US3`).

- [x] T011 [US1][US2] Write failing Compose UI tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/home/presentation/HomeScreenTest.kt` verifying `home_subtitle` + Refresh button, all 3 destination entries (`Tasks`, `Account`, `Sync Status`), `Loading`/`Empty`/`Error` states, click callbacks, and large-font/adaptive visibility (`FR-001`, `FR-002`, `FR-003`, `FR-005`, `US1`, `US2`, `SC-001`, `SC-003`)
- [x] T012 [US1][US2] Add auto-mirrored back icon `app/src/main/res/drawable/ic_arrow_back.xml`, localized strings in `app/src/main/res/values/strings.xml`, and update `HomeScreen.kt` with adaptive layout, >=48dp touch targets, and light/dark/enlarged-font `@Preview`s (`FR-001`, `FR-002`, `FR-003`, `FR-005`, `US1`, `US2`)
- [x] T013 [US1][US2][US3] Write failing Compose UI tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/home/presentation/PlaceholderScreensTest.kt` verifying `TasksPlaceholderScreen`, `AccountPlaceholderScreen`, `SyncStatusPlaceholderScreen`, top-bar Back action, and `UnavailableDestinationContent` (`Try again` + `Return to Home`) (`FR-002`, `FR-003`, `FR-004`, `FR-005`, `US1`, `US2`, `US3`, `SC-004`)
- [x] T014 [US1][US2][US3] Implement `PlaceholderComponents.kt` (`PlaceholderDestinationScaffold`, `UnavailableDestinationContent` with light/dark/enlarged-font previews) and dedicated `TasksPlaceholderScreen.kt`, `AccountPlaceholderScreen.kt`, `SyncStatusPlaceholderScreen.kt` under `app/src/main/kotlin/com/harid/fieldopslite/feature/home/presentation/` (`FR-002`, `FR-003`, `FR-004`, `FR-005`, `US1`, `US2`, `US3`)
- [x] T015 [US1][US3] Write failing Compose Navigation 3 tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt` verifying Home → Tasks/Account/Sync Status navigation, top-bar Back and system Back return to Home, no duplicate entries on repeated tap/retry, and unknown-key unavailable fallback with `Return to Home` (`FR-001`, `FR-002`, `FR-004`, `US1`, `US3`, `SC-001`, `SC-002`, `SC-004`)
- [x] T016 [US1][US3] Update `app/src/main/kotlin/com/harid/fieldopslite/navigation/MainNavigation.kt` to host `AppNavigator`, `HomeKey`, `TasksPlaceholderKey`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey`, and `entryProvider(fallback = ...)` unavailable destination recovery (`FR-001`, `FR-002`, `FR-004`, `US1`, `US3`)

---

## Phase 6: Polish & Final Quality Gates

**Purpose**: Verify full Definition of Done (`AGENTS.md` §12), requirement traceability, and clean formatting (`FR-007`).

- [x] T017 [US1][US2][US3] Run full configured verification suite (`./gradlew.bat assembleDebug`, `./gradlew.bat testDebugUnitTest`, `./gradlew.bat lintDebug`, `./gradlew.bat spotlessCheck`, `./gradlew.bat compileDebugAndroidTestKotlin`, and `connectedDebugAndroidTest` if a device/emulator is available) and verify every `FR-001`–`FR-007` maps to named passing tests

---

## Dependencies & Execution Order

- **Phase 1 (Domain)** → **Phase 2 (Data/DI)** → **Phase 3 (Navigation)** & **Phase 4 (ViewModels)** → **Phase 5 (UI & NavHost)** → **Phase 6 (Polish & Verification)**
- Within every pair, the test task (`T001`, `T003`, `T005`, `T007`, `T009`, `T011`, `T013`, `T015`) MUST be written and observed failing before its corresponding implementation task (`T002`, `T004`, `T006`, `T008`, `T010`, `T012`, `T014`, `T016`).
- Each task (or test+impl TDD pair if preferred—per `AGENTS.md` §11 commit after each green step) stays small and focused on one commit per green step.
