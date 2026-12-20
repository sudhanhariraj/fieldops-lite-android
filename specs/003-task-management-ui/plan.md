# Implementation Plan: Task Management Experience

**Branch**: `feature/003-task-management-ui` (from `feature/002-domain-local-persistence`) | **Date**: 2026-12-18 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `specs/003-task-management-ui/spec.md`

## Summary

Deliver the complete, accessible local task management UI experience inside the existing `:app` module on top of Feature 002's domain use cases and Room persistence (`OwnerScope.DeviceLocal`). Replace Feature 001's placeholder `HomeScreen` / `TasksPlaceholderScreen` shell with an adaptive Navigation 3 application shell starting on **Dashboard** and switching via `NavigationBar` (`< 600.dp`) or `NavigationRail` (`>= 600.dp`) across **Dashboard**, **Tasks**, and **Settings**, with Settings hosting the existing Account and Sync Status placeholders without duplicating destinations. All task counts, upcoming due-dated incomplete tasks (max 5, overdue flagged), search/filter/sort results, validation errors, and mutations consume Feature 002's single-source-of-truth domain use cases and `TaskQueryEvaluator` / `TaskValidator` with zero business logic in Composables or ViewModels.

## Technical Context

**Language/Version**: Kotlin `2.3.20`, Java 17 toolchain (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`)
**Primary Dependencies**:
- All dependencies already declared in `gradle/libs.versions.toml` (**zero new dependencies added**):
  - Jetpack Compose BOM `2026.03.01` (`material3`, `ui`, `ui-tooling-preview`)
  - Jetpack Navigation 3 `1.2.2` (`navigation3-runtime`, `navigation3-ui`) + `lifecycle-viewmodel-navigation3` `2.11.1`
  - Hilt `2.61` (KSP `2.3.15`) + `androidx.hilt:hilt-lifecycle-viewmodel-compose` `1.4.0`
  - Kotlin Coroutines `1.11.0`, `kotlinx-serialization-json` `1.13.0`, standard JDK `java.time.*`
- Vector drawable icons in `app/src/main/res/drawable/` (no `material-icons-extended` dependency needed)

**Storage**: Existing Feature 002 Room `FieldOpsDatabase` (`OwnerScope.DeviceLocal`); no new Room tables, DAOs, or schema changes. Settings Appearance is read-only (`"Follows system theme"`), requiring no local preferences storage.
**Testing**:
- Local unit tests (`app/src/test`, JUnit 5 `5.14.1` + `kotlinx-coroutines-test` + Turbine `1.2.1` + hand-written fakes): `ObserveDashboardSummaryUseCase`, `GetActiveOwnerScopeUseCase`, `GetAppInfoUseCase`, `AppNavigator`, `DashboardViewModel`, `TaskListViewModel`, `TaskDetailViewModel`, `TaskFormViewModel`, `SettingsViewModel`, and UI error/label mappers
- Instrumented / Compose UI tests (`app/src/androidTest`, JUnit 4 `createComposeRule` / `createAndroidComposeRule` + `androidx.test.espresso`): stateless screen tests (content, empty, no-results, validation, error, dark theme, enlarged font scale, accessibility touch targets/semantics) + Navigation 3 compact/expanded navigation + end-to-end local CRUD persistence verification against real Room

**Target Platform**: Android API 28–37 (`:app` single-module Android application)
**Project Type**: Mobile (`:app` single-module Android application)
**Performance Goals**: Instant reactive UI updates from Room `Flow` via Feature 002 use cases, `WhileSubscribed(5_000)` `StateFlow` sharing in ViewModels, stable keys in lazy lists, zero blocking I/O or sorting/filtering in composition
**Constraints**:
- Strictly consume Feature 002's domain use cases (`ObserveTasksUseCase`, `ObserveTaskByIdUseCase`, `GetTaskByIdUseCase`, `CreateTaskUseCase`, `UpdateTaskUseCase`, `UpdateTaskStatusUseCase`, `DeleteTaskUseCase`) — no second source of truth, no duplicate validation/query logic, and no persistence calls in UI/ViewModels
- Pure Kotlin `domain` (`java.time.*`, `kotlinx.coroutines.flow.*`, `javax.inject.Inject`, `AppOutcome` only — zero Android, Compose, Room, or Hilt-Android types)
- ViewModels hold zero `Context`, `Activity`, `Resources`, or Compose types; map errors/labels via `@StringRes` / UI wrapper models
- `detekt` remains deferred until stable Kotlin 2.3 support exists (`AGENTS.md` §12)

**Scale/Scope**: Replaces Feature 001's placeholder launcher (`HomeScreen` / `TasksPlaceholderScreen`) with Dashboard, Task List, Task Detail, Task Form (Create/Edit), and Settings (with Account & Sync Status placeholders)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Gate | Compliance | Notes |
|---|---|---|
| **I. AGENTS.md Is Binding** | PASS | Single `:app`, Kotlin/Compose only, Navigation 3 (`NavKey`, `NavDisplay`, entry decorators, assisted Hilt ViewModels), MVVM + Clean Architecture, Hilt KSP, `minSdk 28` / `targetSdk 37` |
| **II. Test-First (NON-NEGOTIABLE)** | PASS | `tasks.md` strictly places test tasks before implementation tasks for every unit, ViewModel, navigator, and screen, mapped to `FR-001`–`FR-011` and `US1`–`US4` |
| **III. Clean Architecture Boundaries** | PASS | `presentation -> domain <- data`; `ObserveDashboardSummaryUseCase` & `OwnerScopeProvider` keep business logic in pure-Kotlin `domain`; `PackageManagerAppInfoRepository` isolates `Context` to `feature/settings/data`; ViewModels depend strictly on use cases |
| **IV. Spec-Driven Scope** | PASS | Strictly implements clarified Feature 003 scope; excludes authentication, remote sync, theme switcher, and analytics |
| **V. Verified Dependencies** | PASS | Zero new dependencies added to `gradle/libs.versions.toml` or `app/build.gradle.kts` |
| **VI. Complete Features** | PASS | Covers loading, content, empty, no-results, validation, and error states; accessible `>= 48dp` targets and content descriptions; edge-to-edge + `adjustResize` IME handling; adaptive `NavigationBar`/`NavigationRail` & multi-column grids; light/dark/large-font previews |
| **VII. Simplicity** | PASS | Reuses Feature 001 `AccountPlaceholderRoute`, `SyncStatusPlaceholderRoute`, and `UnavailableDestinationScreen`; reuses Feature 002 `TaskQueryEvaluator` and `TaskValidator` with zero duplicate models/caches |
| **Quality Gates** | PASS | `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`, `android` CLI & emulator checks planned; `detekt` deferred per `AGENTS.md` |

*Post-Phase 1 Re-Check*: `research.md`, `data-model.md`, `contracts/task-ui-contracts.md`, and `quickstart.md` preserve single-source-of-truth Feature 002 domain usage, pure-Kotlin domain boundaries, Navigation 3 multi-back-stack handling, and zero dependency additions.

## Project Structure

### Documentation (this feature)

```text
specs/003-task-management-ui/
├── spec.md                                 # Clarified specification
├── plan.md                                 # This file
├── research.md                             # Phase 0 architectural & UX decisions
├── data-model.md                           # Phase 1 domain additions, NavKeys, UiStates
├── quickstart.md                           # Phase 1 validation scenarios & commands
├── contracts/
│   └── task-ui-contracts.md                # Use cases, UiEvents, Effects, Nav3 shell contracts
└── tasks.md                                # TDD task breakdown
```

### Source Code (repository root)

```text
app/src/main/
├── AndroidManifest.xml                                         # Move adjustResize onto MainActivity <activity>
├── res/
│   ├── drawable/                                               # Vector icons (dashboard, tasks, settings, add, search, filter, sort, calendar, delete, edit, etc.)
│   └── values/strings.xml                                      # Localized strings for Dashboard, List, Detail, Form, Settings, validation & errors
└── kotlin/com/harid/fieldopslite/
    ├── core/designsystem/theme/Dimens.kt                       # Add shared UI tokens (icon sizes, card/chip spacing) if needed
    ├── navigation/
    │   ├── NavigationKeys.kt                                   # DashboardKey, TaskListKey, SettingsKey, TaskDetailKey, TaskFormKey, AccountPlaceholderKey, SyncStatusPlaceholderKey
    │   ├── AppNavigator.kt                                     # Multi-stack top-level navigation state + back/reselect handling
    │   └── MainNavigation.kt                                   # Adaptive NavigationBar / NavigationRail shell + NavDisplay + fallback
    ├── feature/
    │   ├── home/                                               # Retain reusable AccountPlaceholderScreen, SyncStatusPlaceholderScreen, UnavailableDestinationScreen, PlaceholderDestinationViewModel; remove obsolete HomeScreen & TasksPlaceholderScreen
    │   ├── settings/
    │   │   ├── domain/
    │   │   │   ├── model/AppInfo.kt & SettingsError.kt
    │   │   │   ├── repository/AppInfoRepository.kt
    │   │   │   └── usecase/GetAppInfoUseCase.kt
    │   │   ├── data/
    │   │   │   ├── PackageManagerAppInfoRepository.kt
    │   │   │   └── di/SettingsModule.kt
    │   │   └── presentation/
    │   │       ├── SettingsUiState.kt, SettingsUiEvent.kt, SettingsEffect.kt
    │   │       ├── SettingsViewModel.kt
    │   │       └── SettingsScreen.kt                           # Appearance ("Follows system theme"), Account & Sync placeholders, App info + previews
    │   └── task/
    │       ├── domain/
    │       │   ├── model/DashboardSummary.kt                   # DashboardSummary & UpcomingTaskItem
    │       │   ├── repository/OwnerScopeProvider.kt
    │       │   └── usecase/
    │       │       ├── GetActiveOwnerScopeUseCase.kt
    │       │       └── ObserveDashboardSummaryUseCase.kt
    │       ├── data/
    │       │   └── datasource/DeviceLocalOwnerScopeProvider.kt # Bound in feature/task/di/TaskModule.kt
    │       └── presentation/
    │           ├── mapper/TaskUiMappers.kt                     # TaskError -> @StringRes, status/priority labels, date formatting
    │           ├── components/TaskUiComponents.kt              # Shared status/priority badges, task summary card, confirmation dialogs
    │           ├── dashboard/
    │           │   ├── DashboardUiState.kt, DashboardUiEvent.kt, DashboardEffect.kt
    │           │   ├── DashboardViewModel.kt
    │           │   └── DashboardScreen.kt                      # Route + stateless screen + light/dark/large-font/expanded previews
    │           ├── list/
    │           │   ├── TaskListUiState.kt, TaskListUiEvent.kt, TaskListEffect.kt
    │           │   ├── TaskListViewModel.kt
    │           │   └── TaskListScreen.kt                       # Search, status/priority filter chips, sort selector, empty vs no-results, error + previews
    │           ├── detail/
    │           │   ├── TaskDetailUiState.kt, TaskDetailUiEvent.kt, TaskDetailEffect.kt
    │           │   ├── TaskDetailViewModel.kt                  # @HiltViewModel(assistedFactory) receiving TaskDetailKey
    │           │   └── TaskDetailScreen.kt                     # Full metadata, status selector, edit & delete confirmation + previews
    │           └── form/
    │               ├── TaskFormUiState.kt, TaskFormUiEvent.kt, TaskFormEffect.kt
    │               ├── TaskFormViewModel.kt                    # @HiltViewModel(assistedFactory) receiving TaskFormKey
    │               └── TaskFormScreen.kt                       # Create/Edit form, DatePickerDialog, validation feedback, Discard dialog + BackHandler + previews
```

**Structure Decision**: Keep the single `:app` module and package-by-feature layout defined in `AGENTS.md` §5. Feature 003 extends `feature/task/` (domain summary/scope helpers + presentation screens) and introduces `feature/settings/` for Settings & Application Info while reusing Feature 001's `AccountPlaceholderRoute`, `SyncStatusPlaceholderRoute`, and `UnavailableDestinationScreen` from `feature/home/` and removing the superseded `HomeScreen` and `TasksPlaceholderScreen` shell.

## Complexity Tracking

No Constitution or `AGENTS.md` violations; no complexity exceptions required.
