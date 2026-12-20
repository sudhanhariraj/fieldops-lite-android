# Research & Architectural Decisions: Task Management Experience

**Feature**: `003-task-management-ui` | **Date**: 2026-12-18

## 1. Consuming Feature 002 Without a Second Source of Truth

- **Decision**: All task reads, search/filter/sort queries, validation, and writes go strictly through Feature 002's existing domain use cases (`ObserveTasksUseCase`, `ObserveTaskByIdUseCase`, `GetTaskByIdUseCase`, `CreateTaskUseCase`, `UpdateTaskUseCase`, `UpdateTaskStatusUseCase`, `DeleteTaskUseCase`) and `TaskQueryEvaluator` / `TaskValidator` under `OwnerScope.DeviceLocal` (via a pure-Kotlin `OwnerScopeProvider` interface bound to `DeviceLocalOwnerScopeProvider`).
- **Rationale**: Prevents duplicate validation logic, duplicate sorting/filtering logic, or local UI caches diverging from Room. Feature 004 can swap `OwnerScopeProvider` from `DeviceLocal` to the active authenticated `OwnerScope.Account` without changing Feature 003 ViewModels or screens.
- **Alternatives considered**:
  - Filtering/sorting tasks inside `TaskListViewModel` or Composables: rejected because Feature 002's `TaskQueryEvaluator` already implements canonical search/filter/sort and `SC-003` requires identical query results.
  - Hardcoding `OwnerScope.DeviceLocal` directly in every ViewModel: rejected in favor of injecting `GetActiveOwnerScopeUseCase` (wrapping `OwnerScopeProvider`), preserving `AGENTS.md` use-case-only ViewModel dependencies and easing Feature 004 integration.

## 2. Dashboard Aggregation & Overdue Evaluation in Domain

- **Decision**: Add `ObserveDashboardSummaryUseCase` (plus pure-Kotlin `DashboardSummary` and `UpcomingTaskItem` models) in `feature/task/domain/` that composes Feature 002's `ObserveTasksUseCase(ownerScope, TaskQuery())`, `TaskQueryEvaluator`, and `TimeProvider` (`ZoneId.systemDefault()` or injected `ZoneId` / `TimeProvider` instant-to-`LocalDate` conversion) to compute total/per-status counts, filter incomplete (`TODO`, `IN_PROGRESS`) tasks with `dueDate != null`, sort via `TaskQuery(statuses = setOf(TODO, IN_PROGRESS), sortBy = TaskSortOption.DUE_DATE, sortDirection = SortDirection.ASCENDING)`, cap at 5 items, and compute `isOverdue = dueDate.isBefore(today)`.
- **Rationale**: Keeps business rules (status counting, upcoming eligibility, top-5 cap, overdue check) out of `DashboardViewModel` and `DashboardScreen` (`AGENTS.md` §5 & §6) and makes them fast, deterministic JUnit 5 unit tests with `FakeTaskRepository` + fixed `TimeProvider`.
- **Alternatives considered**:
  - Computing counts and overdue logic inside `DashboardViewModel`: rejected per explicit owner rule against business logic in ViewModels or Composables.
  - Adding a new SQL query in Room DAO for counts: rejected as unnecessary second query path when `ObserveTasksUseCase` already streams the single source of truth reactively.

## 3. Adaptive Top-Level Navigation 3 Shell (`Dashboard`, `Tasks`, `Settings`)

- **Decision**: Replace Feature 001's `HomeKey` / `HomeScreen` / `TasksPlaceholderKey` / `TasksPlaceholderScreen` shell with a Navigation 3 root host (`MainNavigation`) managing three top-level back stacks (`DashboardKey`, `TaskListKey`, `SettingsKey`, starting on `DashboardKey`) plus secondary routes (`TaskDetailKey(taskId)`, `TaskFormKey(taskId?)`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey`) and preserving the `UnavailableDestinationScreen` fallback. Render `NavigationBar` when `maxWidth < FieldOpsDimens.ExpandedWidthBreakpoint` (`600.dp`) and `NavigationRail` when `maxWidth >= 600.dp` on top-level destinations, hiding top-level nav chrome on focused secondary screens (`TaskDetailKey`, `TaskFormKey`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey`).
- **Rationale**: Matches official Navigation 3 multiple-back-stack guidance (`rememberSaveableStateHolderNavEntryDecorator()` + `rememberViewModelStoreNavEntryDecorator()`), preserves `AppNavigator` pure-Kotlin controller testability, uses Material 3 `NavigationBar` and `NavigationRail` already in `androidx.compose.material3` (zero new dependencies), and reuses Feature 001's `AccountPlaceholderRoute` and `SyncStatusPlaceholderRoute` from Settings without duplicating destinations.
- **Alternatives considered**:
  - Adding `material3-adaptive-navigation-suite`: rejected because `NavigationBar` + `NavigationRail` are already available in `androidx.compose.material3` and explicitly requested without needing a new dependency.
  - Keeping `HomeScreen` as a launcher in front of Dashboard: rejected per explicit user decision to make Dashboard the start screen.

## 4. Calendar Due Date Picker & Timezone Safety

- **Decision**: Use Material 3 `DatePickerDialog` + `DatePicker` for choosing an optional due date in `TaskFormScreen`, converting `selectedDateMillis` (which Material 3 `DatePicker` emits as UTC midnight epoch millis) to `java.time.LocalDate` via `Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()` and back via `dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()`.
- **Rationale**: Preserves Feature 002 `FR-018` calendar-date invariance across timezones and DST while keeping due-date entry accessible and error-free on touch/keyboard devices. Validation on save still runs through Feature 002's `CreateTaskUseCase` / `UpdateTaskUseCase` (`TaskValidator`).
- **Alternatives considered**:
  - Raw text input for `YYYY-MM-DD`: rejected as primary UX because a Material 3 calendar picker is far more ergonomic and accessible on mobile/tablet while still producing strict `LocalDate`.

## 5. Unsaved Form Changes & System Back Interception

- **Decision**: Track `initialFormSnapshot` vs. current draft fields (`title`, `description`, `priority`, `status`, `dueDate`) in `TaskFormViewModel` to compute `hasUnsavedChanges`. Intercept both the top-bar back/close button and system/predictive back (`BackHandler(enabled = uiState.hasUnsavedChanges)`) with `TaskFormUiEvent.RequestNavigateBack`, showing a "Discard changes?" `AlertDialog` with explicit **Keep editing** and **Discard** actions only when `hasUnsavedChanges == true`.
- **Rationale**: Ensures consistent behavior for gesture back, hardware back, and top-bar back without storing business logic in Composables.
- **Alternatives considered**:
  - Intercepting back only in the TopAppBar button: rejected because Android system back gestures would bypass the guard.

## 6. Settings & Application Info Clean Architecture

- **Decision**: Create `feature/settings/` (`domain`, `data`, `presentation`, `di`) with `AppInfo` model + `GetAppInfoUseCase` in `domain` and `PackageManagerAppInfoRepository` in `data` (reading `versionName` / `versionCode` safely via `Context` in `data`, never in `ViewModel` or `domain`). `SettingsScreen` displays a read-only Appearance entry (`"Follows system theme"`), clearly marked Account and Sync Status placeholder entries navigating to `AccountPlaceholderKey` and `SyncStatusPlaceholderKey`, and Application Info (`appName`, `versionName`).
- **Rationale**: Satisfies `AGENTS.md` §5 ("ViewModels hold no `Context`, `Activity`, `Resources`") and `FR-009` without introducing a theme picker or preference storage.
- **Alternatives considered**:
  - Reading `PackageManager` inside `SettingsViewModel` or Composable: rejected because ViewModels must not hold `Context` and `BuildConfig` is disabled (`buildConfig = false` in `app/build.gradle.kts`).

## 7. Zero New Dependencies & Existing Quality Gates

- **Decision**: Add **zero** new dependencies in `gradle/libs.versions.toml` / `app/build.gradle.kts`. Use vector drawables in `app/src/main/res/drawable/` for icons (matching Feature 001's `ic_arrow_back.xml` pattern) and existing Compose Material 3 / Navigation 3 / Hilt / Room / JUnit 5 / Turbine / Coroutines-Test libraries.
- **Rationale**: Honors `AGENTS.md` §4 and keeps APK size and build determinism tight.
- **Alternatives considered**: Adding `material-icons-extended`: unnecessary for ~10 standard UI icons and would bloat debug/release builds and require dependency approval.
