---
description: "TDD task list for Feature 003: Task Management Experience"
---

# Tasks: Task Management Experience

**Input**: Design documents from `/specs/003-task-management-ui/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/task-ui-contracts.md`, `quickstart.md`

**Tests**: Mandatory TDD per `AGENTS.md` §11 and Constitution Principle II (Red → Green → Refactor). Every implementation task is preceded by its failing test task tagged with requirement/story IDs (`FR-xxx`, `USx`, `SC-xxx`).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`, `[US2]`, `[US3]`, `[US4]`) for story phases only
- Exact file paths included in every task

---

## Phase 1: Setup (Shared Resources & Manifest)

**Purpose**: Configure IME edge-to-edge behavior, shared spacing/icon tokens, vector icons, and localized strings required across Feature 003 screens.

- [x] T001 Configure `android:windowSoftInputMode="adjustResize"` directly on `.MainActivity` `<activity>` in `app/src/main/AndroidManifest.xml` (`FR-006`, `FR-011`)
- [x] T002 [P] Add shared Feature 003 spacing, icon-size, chip, and adaptive column tokens to `FieldOpsDimens` in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Dimens.kt` (`FR-011`)
- [x] T003 [P] Add vector drawable icons (`ic_dashboard`, `ic_tasks`, `ic_settings`, `ic_add`, `ic_search`, `ic_filter_list`, `ic_sort`, `ic_calendar`, `ic_edit`, `ic_delete`, `ic_close`, `ic_chevron_right`, `ic_info`) in `app/src/main/res/drawable/` (`FR-001`–`FR-009`, `FR-011`)
- [x] T004 [P] Add user-visible labels, validation messages, confirmation prompts, empty/no-results/error copy, and content descriptions to `app/src/main/res/values/strings.xml` (`FR-001`–`FR-011`)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Domain scope provider bridging Feature 002 `OwnerScope`, shared UI error/label mappers, shared UI components, and Navigation 3 multi-stack infrastructure.

**⚠️ CRITICAL**: Complete before User Stories 1–4.

### Tests (Write First — Must Fail Before Implementation)

- [x] T005 [P] Write unit tests for `GetActiveOwnerScopeUseCase` (`FR-010`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/GetActiveOwnerScopeUseCaseTest.kt`
- [x] T006 [P] Write unit tests for `TaskUiMappers` (all `TaskError` subtypes to `@StringRes`, `TaskStatus`/`TaskPriority` labels, calendar `LocalDate` & `Instant` formatting) (`FR-006`, `FR-008`, `FR-010`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/mapper/TaskUiMappersTest.kt`
- [x] T007 [P] Write unit tests for multi-stack `AppNavigator` (tab switching among `DashboardKey`/`TaskListKey`/`SettingsKey`, secondary route push/pop, duplicate suppression, return to root `DashboardKey`) (`FR-001`, `FR-002`, `FR-009`) in `app/src/test/kotlin/com/harid/fieldopslite/navigation/AppNavigatorTest.kt`

### Implementation

- [x] T008 Create pure-Kotlin `OwnerScopeProvider` interface and `GetActiveOwnerScopeUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/repository/OwnerScopeProvider.kt` and `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/GetActiveOwnerScopeUseCase.kt` (depends on T005)
- [x] T009 Implement `DeviceLocalOwnerScopeProvider` returning `OwnerScope.DeviceLocal` and bind it in `TaskModule` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/data/datasource/DeviceLocalOwnerScopeProvider.kt` and `app/src/main/kotlin/com/harid/fieldopslite/feature/task/di/TaskModule.kt` (depends on T008)
- [x] T010 [P] Implement `TaskUiMappers` (mapping Feature 002 `TaskError`, `TaskStatus`, `TaskPriority`, `LocalDate`, and `Instant` to UI resources/display models) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/mapper/TaskUiMappers.kt` (depends on T004, T006)
- [x] T011 [P] Create shared accessible UI components (status/priority chips, task summary card, loading/empty/error state views) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/components/TaskUiComponents.kt` (depends on T002, T003, T004, T010)
- [x] T012 Define Navigation 3 `@Serializable NavKey` routes (`DashboardKey`, `TaskListKey`, `SettingsKey`, `TaskDetailKey`, `TaskFormKey`, retaining `AccountPlaceholderKey` and `SyncStatusPlaceholderKey`) and update multi-stack `AppNavigator` in `app/src/main/kotlin/com/harid/fieldopslite/navigation/NavigationKeys.kt` and `app/src/main/kotlin/com/harid/fieldopslite/navigation/AppNavigator.kt` (depends on T007)
- [x] T013 Implement `TopLevelNavigationShell` rendering Material 3 `NavigationBar` (`< 600.dp`) and `NavigationRail` (`>= 600.dp`) for `DashboardKey`, `TaskListKey`, and `SettingsKey` in `app/src/main/kotlin/com/harid/fieldopslite/navigation/TopLevelNavigationShell.kt` (depends on T002, T003, T004, T012)

**Checkpoint**: Domain scope provider, UI mappers/components, and Navigation 3 multi-stack shell compile and unit tests pass.

---

## Phase 3: User Story 1 - Review my workload (Priority: P1) 🎯 MVP

**Goal**: Deliver the Dashboard as the start screen with reactive total and per-status (`TODO`/`IN_PROGRESS`/`COMPLETED`) counts, up to 5 upcoming incomplete due-dated tasks sorted earliest-first (with overdue tasks clearly flagged and completed/undated tasks excluded), empty state guidance, quick-create action, and navigation to the full task list.

**Independent Test**: Seed known tasks across statuses and due dates (including overdue, completed, and undated) and verify counts, upcoming list order/cap/exclusions, empty state, error recovery, and quick-create/open actions (`US1`, `FR-001`, `FR-005`, `SC-002`).

### Tests for User Story 1 (Write First — Must Fail Before Implementation)

- [x] T014 [P] [US1] Write JUnit 5 unit tests for `ObserveDashboardSummaryUseCase` (status counts, max-5 cap, earliest due-date ordering via `TaskQueryEvaluator`, `isOverdue` flag, exclusion of `COMPLETED` and `dueDate == null`, `TaskError` propagation) (`US1`, `FR-001`, `FR-010`, `SC-002`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCaseTest.kt`
- [x] T015 [P] [US1] Write ViewModel unit tests with Turbine for `DashboardViewModel` (Loading -> Empty / Content / Error states, Retry, quick-create, view-all, open-task effects) (`US1`, `FR-001`, `FR-005`, `SC-002`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardViewModelTest.kt`
- [x] T016 [P] [US1] Write Compose UI tests for stateless `DashboardScreen` covering content counts, upcoming tasks + overdue indicator, empty state, error retry, dark mode, large font scale, and accessibility touch targets (`US1`, `FR-001`, `FR-005`, `FR-011`, `SC-004`, `SC-005`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardScreenTest.kt`

### Implementation for User Story 1

- [x] T017 [P] [US1] Create pure-Kotlin `DashboardSummary` (`data-model.md`: `DashboardSummary.totalCount`, `DashboardSummary.todoCount`, `DashboardSummary.inProgressCount`, `DashboardSummary.completedCount`, `DashboardSummary.upcomingTasks`) and `UpcomingTaskItem` (`data-model.md`: `UpcomingTaskItem.task`, `UpcomingTaskItem.isOverdue`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/model/DashboardSummary.kt` (depends on T014)
- [x] T018 [US1] Implement `ObserveDashboardSummaryUseCase` delegating solely to Feature 002 `ObserveTasksUseCase`, `TaskQueryEvaluator`, and `TimeProvider` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCase.kt` (depends on T014, T017)
- [x] T019 [P] [US1] Define `DashboardUiState` (`data-model.md`: `DashboardUiState.Loading`, `DashboardUiState.Empty`, `DashboardUiState.Content`, `DashboardUiState.Error`), `DashboardUiEvent`, and `DashboardEffect` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardContract.kt` (depends on T015, T017)
- [x] T020 [US1] Implement `DashboardViewModel` (`@HiltViewModel`) consuming `GetActiveOwnerScopeUseCase` and `ObserveDashboardSummaryUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardViewModel.kt` (depends on T008, T015, T018, T019)
- [x] T021 [US1] Implement `DashboardRoute` and stateless adaptive `DashboardScreen` (with Loading/Content/Empty/Error, light/dark, large-font, and expanded previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardScreen.kt` (depends on T011, T016, T019, T020)

**Checkpoint**: User Story 1 (`Dashboard`) passes all domain, ViewModel, and Compose UI tests independently.

---

## Phase 4: User Story 2 - Create and maintain tasks (Priority: P1)

**Goal**: Enable full local task creation, inspection (all metadata per `FR-008`), editing, status transitions, delete confirmation (`FR-007`), Feature 002 domain validation feedback (`FR-006`), and unsaved-changes discard confirmation (`FR-006`, Edge Cases).

**Independent Test**: Complete create -> inspect -> edit -> status change -> delete cancel -> delete confirm flows in UI tests and against Room persistence, verifying validation error display and "Discard changes?" dialog only when dirty (`US2`, `FR-003`, `FR-006`, `FR-007`, `FR-008`, `SC-001`).

### Tests for User Story 2 (Write First — Must Fail Before Implementation)

- [x] T022 [P] [US2] Write ViewModel unit tests with Turbine for `TaskDetailViewModel` (Loading -> Content / NotFound / Error, live task updates while open, `ChangeStatus` via `UpdateTaskStatusUseCase`, `RequestDelete`/`DismissDeleteConfirmation`/`ConfirmDelete` via `DeleteTaskUseCase`, `EditClicked` effect) (`US2`, `FR-003`, `FR-007`, `FR-008`, `FR-010`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailViewModelTest.kt`
- [x] T023 [P] [US2] Write ViewModel unit tests with Turbine for `TaskFormViewModel` (Create mode defaults, Edit mode prefill via `GetTaskByIdUseCase`, validation error mapping from Feature 002 `CreateTaskUseCase`/`UpdateTaskUseCase` for `BlankTitle`/`TitleTooLong`/`DescriptionTooLong`, `hasUnsavedChanges` dirty tracking, `RequestNavigateBack` showing `showDiscardDialog` only when dirty, `ConfirmDiscardAndNavigateBack`, `DueDateChanged`) (`US2`, `FR-003`, `FR-006`, `FR-010`, `SC-001`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormViewModelTest.kt`
- [x] T024 [P] [US2] Write Compose UI tests for stateless `TaskDetailScreen` (all `FR-008` fields, status change actions, delete confirmation dialog cancel & confirm, NotFound/Error recovery, dark/large-font accessibility) (`US2`, `FR-003`, `FR-007`, `FR-008`, `FR-011`, `SC-004`, `SC-005`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailScreenTest.kt`
- [x] T025 [P] [US2] Write Compose UI tests for stateless `TaskFormScreen` (create/edit fields, validation error messages, Material 3 date picker trigger & clear due date, "Discard changes?" dialog stay vs. discard, dark/large-font/IME visibility) (`US2`, `FR-003`, `FR-006`, `FR-011`, `SC-004`, `SC-005`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormScreenTest.kt`

### Implementation for User Story 2

- [x] T026 [P] [US2] Define `TaskDetailUiState` (`data-model.md`: `TaskDetailUiState.Loading`, `TaskDetailUiState.Content.task`, `TaskDetailUiState.Content.isUpdatingStatus`, `TaskDetailUiState.Content.isDeleting`, `TaskDetailUiState.Content.showDeleteConfirmation`, `TaskDetailUiState.Content.actionErrorResId`, `TaskDetailUiState.NotFound.messageResId`, `TaskDetailUiState.Error.messageResId`), `TaskDetailUiEvent`, and `TaskDetailEffect` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailContract.kt` (depends on T022)
- [x] T027 [US2] Implement `TaskDetailViewModel` (`@HiltViewModel(assistedFactory = ...)` receiving `TaskDetailKey`) consuming `GetActiveOwnerScopeUseCase`, `ObserveTaskByIdUseCase`, `UpdateTaskStatusUseCase`, and `DeleteTaskUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailViewModel.kt` (depends on T008, T022, T026)
- [x] T028 [US2] Implement `TaskDetailRoute` and stateless adaptive `TaskDetailScreen` (all `FR-008` fields, status selector, edit action, delete confirmation dialog, NotFound/Error states, light/dark/large-font previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailScreen.kt` (depends on T011, T024, T026, T027)
- [x] T029 [P] [US2] Define `TaskFormUiState` (`data-model.md`: `TaskFormUiState.mode`, `TaskFormUiState.isLoading`, `TaskFormUiState.loadErrorResId`, `TaskFormUiState.title`, `TaskFormUiState.description`, `TaskFormUiState.priority`, `TaskFormUiState.status`, `TaskFormUiState.dueDate`, `TaskFormUiState.titleError`, `TaskFormUiState.descriptionError`, `TaskFormUiState.generalErrorResId`, `TaskFormUiState.isSaving`, `TaskFormUiState.hasUnsavedChanges`, `TaskFormUiState.showDiscardDialog`), `TaskFormUiEvent`, and `TaskFormEffect` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormContract.kt` (depends on T023)
- [x] T030 [US2] Implement `TaskFormViewModel` (`@HiltViewModel(assistedFactory = ...)` receiving `TaskFormKey`) consuming `GetActiveOwnerScopeUseCase`, `GetTaskByIdUseCase`, `CreateTaskUseCase`, and `UpdateTaskUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormViewModel.kt` (depends on T008, T010, T023, T029)
- [x] T031 [US2] Implement `TaskFormRoute` and stateless adaptive `TaskFormScreen` (Create/Edit fields, UTC-midnight calendar `DatePickerDialog` + clear date, validation error display, `BackHandler` + "Discard changes?" confirmation dialog, IME `fitInside`/`imePadding`, light/dark/large-font previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormScreen.kt` (depends on T011, T025, T029, T030)

**Checkpoint**: User Story 2 (`TaskDetail` & `TaskForm`) passes all ViewModel and Compose UI tests independently.

---

## Phase 5: User Story 3 - Find a task (Priority: P2)

**Goal**: Provide a reactive Task List screen backed directly by Feature 002's `ObserveTasksUseCase(ownerScope, TaskQuery)` with title/description search, status and priority filters, sorting (`CREATED_AT`, `DUE_DATE`, `PRIORITY`), quick status changes, distinct empty vs. no-results states with clear-criteria action, and recoverable error state.

**Independent Test**: Seed tasks with varied text, statuses, priorities, and due dates; verify search, filter, sort, clear-criteria, empty vs. no-results states, and error recovery match Feature 002 `TaskQueryEvaluator` results (`US3`, `FR-002`, `FR-004`, `FR-005`, `SC-003`).

### Tests for User Story 3 (Write First — Must Fail Before Implementation)

- [x] T032 [P] [US3] Write ViewModel unit tests with Turbine for `TaskListViewModel` (reactive `ObserveTasksUseCase` stream with `TaskQuery`, search/status/priority/sort criteria updates, `ClearCriteria`, `Empty` vs `NoResults` (`hasAnyFilterOrSearch`), `ChangeTaskStatus` via `UpdateTaskStatusUseCase`, `Retry`, navigation effects) (`US3`, `FR-002`, `FR-004`, `FR-005`, `FR-010`, `SC-003`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListViewModelTest.kt`
- [x] T033 [P] [US3] Write Compose UI tests for stateless `TaskListScreen` (search field, status/priority filter chips, sort menu, task rows with stable keys, empty state vs. no-results + clear criteria, error retry, adaptive grid/dark/large-font accessibility) (`US3`, `FR-002`, `FR-004`, `FR-005`, `FR-011`, `SC-004`, `SC-005`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListScreenTest.kt`

### Implementation for User Story 3

- [x] T034 [P] [US3] Define `TaskListUiState` (`data-model.md`: `TaskListUiState.criteria`, `TaskListUiState.isLoading`, `TaskListUiState.tasks`, `TaskListUiState.errorMessageResId`, `TaskListUiState.hasAnyFilterOrSearch`), `TaskListUiEvent`, and `TaskListEffect` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListContract.kt` (depends on T032)
- [x] T035 [US3] Implement `TaskListViewModel` (`@HiltViewModel`) consuming `GetActiveOwnerScopeUseCase`, `ObserveTasksUseCase`, and `UpdateTaskStatusUseCase` (delegating all search/filter/sort evaluation strictly to Feature 002) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListViewModel.kt` (depends on T008, T032, T034)
- [x] T036 [US3] Implement `TaskListRoute` and stateless adaptive `TaskListScreen` (search input, status/priority filter chips, sort selector, `LazyVerticalGrid(GridCells.Adaptive(...))` / list with stable `task.id` keys, empty vs. no-results + clear criteria, error state, light/dark/large-font/expanded previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListScreen.kt` (depends on T011, T033, T034, T035)

**Checkpoint**: User Story 3 (`TaskList`) passes all ViewModel and Compose UI tests independently.

---

## Phase 6: User Story 4 - Adjust app settings (Priority: P3)

**Goal**: Provide a Settings screen with a read-only Appearance entry (`"Follows system theme"`), clearly marked Account and Sync Status placeholders linking to the existing Feature 001 placeholder screens without duplicating destinations, and application information (`appName`, `versionName`).

**Independent Test**: Open Settings and verify read-only `"Follows system theme"`, clearly unavailable Account and Sync Status placeholder entries, navigation to existing Account/Sync placeholder screens, and app info display (`US4`, `FR-009`).

### Tests for User Story 4 (Write First — Must Fail Before Implementation)

- [x] T037 [P] [US4] Write JUnit 5 unit tests for `GetAppInfoUseCase` and `SettingsViewModel` (Loading -> Content / Error, `Retry`, `OpenAccountPlaceholder`, `OpenSyncStatusPlaceholder` effects) (`US4`, `FR-009`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsViewModelTest.kt`
- [x] T038 [P] [US4] Write Compose UI tests for stateless `SettingsScreen` (read-only `"Follows system theme"`, unavailable Account/Sync placeholders, app version display, dark/large-font/accessibility) (`US4`, `FR-009`, `FR-011`, `SC-004`, `SC-005`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsScreenTest.kt`

### Implementation for User Story 4

- [x] T039 [P] [US4] Create pure-Kotlin `AppInfo` (`data-model.md`: `AppInfo.appName`, `AppInfo.versionName`, `AppInfo.versionCode`), `SettingsError`, `AppInfoRepository`, and `GetAppInfoUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/domain/` (depends on T037)
- [x] T040 [US4] Implement `PackageManagerAppInfoRepository` and Hilt `SettingsModule` in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/data/PackageManagerAppInfoRepository.kt` and `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/di/SettingsModule.kt` (depends on T039)
- [x] T041 [P] [US4] Define `SettingsUiState` (`data-model.md`: `SettingsUiState.Loading`, `SettingsUiState.Content.appInfo`, `SettingsUiState.Content.appearanceSummaryResId`, `SettingsUiState.Content.accountPlaceholderAvailable`, `SettingsUiState.Content.syncPlaceholderAvailable`, `SettingsUiState.Error.messageResId`), `SettingsUiEvent`, and `SettingsEffect` in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsContract.kt` (depends on T037, T039)
- [x] T042 [US4] Implement `SettingsViewModel` (`@HiltViewModel`) consuming `GetAppInfoUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsViewModel.kt` (depends on T037, T039, T041)
- [x] T043 [US4] Implement `SettingsRoute` and stateless adaptive `SettingsScreen` (read-only Appearance `"Follows system theme"`, Account & Sync Status placeholder cards, App Info, light/dark/large-font previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsScreen.kt` (depends on T038, T041, T042)

**Checkpoint**: User Story 4 (`Settings`) passes all unit and Compose UI tests independently.

---

## Phase 7: Navigation Integration, Obsolete Shell Cleanup & End-to-End Verification

**Purpose**: Wire all Feature 003 routes into `MainNavigation.kt` with `DashboardKey` as the start screen, retire the superseded Feature 001 `HomeScreen` / `TasksPlaceholderScreen` shell while retaining `AccountPlaceholderRoute`, `SyncStatusPlaceholderRoute`, and `UnavailableDestinationScreen`, and verify end-to-end persistence and quality gates.

### Tests (Write First — Must Fail Before Integration Cleanup)

- [x] T044 Write end-to-end Navigation 3 & Room persistence instrumented tests covering: Dashboard start screen, compact `NavigationBar` vs. expanded `NavigationRail` across Dashboard/Tasks/Settings, Settings -> Account & Sync placeholder round-trips, create -> inspect -> edit -> status change -> delete confirm journey, search/filter/sort matching Room state, and unknown-key fallback return to Dashboard (`FR-001`–`FR-011`, `SC-001`–`SC-004`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt`, `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationFallbackTest.kt`, and `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/TopLevelNavigationShellTest.kt`

### Integration & Cleanup

- [x] T045 Wire `DashboardRoute`, `TaskListRoute`, `TaskDetailRoute`, `TaskFormRoute`, `SettingsRoute`, `AccountPlaceholderRoute`, `SyncStatusPlaceholderRoute`, and `UnavailableDestinationScreen` fallback into `MainNavigation` using `TopLevelNavigationShell`, `rememberSaveableStateHolderNavEntryDecorator()`, `rememberViewModelStoreNavEntryDecorator()`, and `DashboardKey` as start destination in `app/src/main/kotlin/com/harid/fieldopslite/navigation/MainNavigation.kt` (depends on T012, T013, T021, T028, T031, T036, T043, T044)
- [x] T046 Remove superseded Feature 001 `HomeScreen` / `HomeViewModel` / `HomeContract` / `TasksPlaceholderScreen` / `GetHomeDestinationsUseCase` / `GetHomeStatusUseCase` (plus obsolete `HomeScreenTest` and `HomeViewModelTest`) while retaining `HomeModule`, `DestinationRepository`, `LoadDestinationUseCase`, `AccountPlaceholderRoute`, `SyncStatusPlaceholderRoute`, `PlaceholderDestinationViewModel`, and `UnavailableDestinationScreen`, and update `PlaceholderScreensTest.kt` (`FR-001`, `FR-009`) (depends on T045)

### Quality Gates & Verification

- [x] T047 Verify clean-architecture boundaries (pure Kotlin `domain`, ViewModels depend only on use cases, zero duplicate validation/query logic) and run full Definition of Done checks (`./gradlew.bat assembleDebug`, `./gradlew.bat testDebugUnitTest`, `./gradlew.bat lintDebug`, `./gradlew.bat spotlessCheck`, `./gradlew.bat connectedDebugAndroidTest`), `android analyze`, `android preview`, and interactive emulator walkthrough per `specs/003-task-management-ui/quickstart.md` (depends on T045, T046)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately (`T001`–`T004`, mostly parallel).
- **Phase 2 (Foundational)**: Depends on Phase 1 (`T005`–`T013`). Blocks all user stories.
- **Phase 3 (US1 - Dashboard, P1 MVP)**: Depends on Phase 2 (`T014`–`T021`).
- **Phase 4 (US2 - Task Detail & Form, P1)**: Depends on Phase 2 (`T022`–`T031`). Can run in parallel with US1/US3/US4.
- **Phase 5 (US3 - Task List Search/Filter/Sort, P2)**: Depends on Phase 2 (`T032`–`T036`). Can run in parallel with US1/US2/US4.
- **Phase 6 (US4 - Settings, P3)**: Depends on Phase 2 (`T037`–`T043`). Can run in parallel with US1/US2/US3.
- **Phase 7 (Navigation Integration & Verification)**: Depends on Phases 3–6 (`T044`–`T047`).

### Parallel Opportunities

- Phase 1: `T002`, `T003`, `T004` run in parallel.
- Phase 2: `T005`, `T006`, `T007` run in parallel; `T010` and `T011` after `T006`.
- Phases 3–6: Once Phase 2 is complete, `US1`, `US2`, `US3`, and `US4` have disjoint presentation/domain files and can be tested/implemented independently before Phase 7 wires them together in `MainNavigation.kt`.

---

## Parallel Example: User Story 1 (MVP)

```bash
# Write all failing US1 tests first (Red):
T014: ObserveDashboardSummaryUseCaseTest.kt
T015: DashboardViewModelTest.kt
T016: DashboardScreenTest.kt

# Create domain model & UI contract in parallel:
T017: DashboardSummary.kt
T019: DashboardContract.kt

# Implement use case -> ViewModel -> Screen (Green):
T018 -> T020 -> T021
```

---

## Implementation Strategy

### MVP First (User Story 1)
1. Complete Phase 1 (Setup) + Phase 2 (Foundational).
2. Complete Phase 3 (User Story 1: Dashboard) and verify `T014`–`T016` pass.
3. Deliver Phase 4 (User Story 2: Create/Detail/Edit/Delete) and Phase 5 (User Story 3: Search/Filter/Sort) for full task lifecycle.
4. Deliver Phase 6 (User Story 4: Settings) and complete Phase 7 (`MainNavigation` wiring, obsolete shell removal, and full verification gates).
