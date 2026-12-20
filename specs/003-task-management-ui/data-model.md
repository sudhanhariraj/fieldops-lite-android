# Data Model & UI State Specification: Task Management Experience

**Feature**: `003-task-management-ui` | **Date**: 2026-12-18

This feature reuses Feature 002's persisted `Task`, `TaskDraft`, `TaskPriority`, `TaskStatus`, `TaskQuery`, `TaskSortOption`, `SortDirection`, `OwnerScope`, and `TaskError` types without introducing any new Room tables or duplicate persistence entities.

---

## 1. Domain Models Added in `feature/task/domain/model/` (Pure Kotlin)

### `DashboardSummary`
Aggregate workload view computed reactively from `ObserveTasksUseCase(ownerScope, TaskQuery())` inside `ObserveDashboardSummaryUseCase`:

| Field | Type | Constraints / Derivation |
|---|---|---|
| `totalCount` | `Int` | Exact count of active (non-deleted) tasks in `ownerScope`; `>= 0` |
| `todoCount` | `Int` | Count of active tasks with `status == TaskStatus.TODO`; `>= 0` |
| `inProgressCount` | `Int` | Count of active tasks with `status == TaskStatus.IN_PROGRESS`; `>= 0` |
| `completedCount` | `Int` | Count of active tasks with `status == TaskStatus.COMPLETED`; `>= 0` |
| `upcomingTasks` | `List<UpcomingTaskItem>` | Up to **5** tasks where `status in {TODO, IN_PROGRESS}` and `dueDate != null`, ordered by `TaskSortOption.DUE_DATE` ascending via `TaskQueryEvaluator` |

### `UpcomingTaskItem`
| Field | Type | Constraints / Derivation |
|---|---|---|
| `task` | `Task` | Feature 002 domain `Task` (`dueDate != null`, `status != COMPLETED`) |
| `isOverdue` | `Boolean` | `true` iff `task.dueDate.isBefore(currentLocalDate)` relative to `TimeProvider.now()` |

---

## 2. Domain Model Added in `feature/settings/domain/model/` (Pure Kotlin)

### `AppInfo`
| Field | Type | Constraints / Derivation |
|---|---|---|
| `appName` | `String` | Non-blank application display name |
| `versionName` | `String` | Installed package `versionName` (fallback `"1.0"` if unavailable) |
| `versionCode` | `Long` | Installed package `longVersionCode` (`>= 1L`) |

---

## 3. Navigation 3 Route Keys (`navigation/NavigationKeys.kt`)

All routes are `@Serializable` types implementing `androidx.navigation3.runtime.NavKey`:

| Key | Kind | Arguments | Purpose |
|---|---|---|---|
| `DashboardKey` | `data object` | — | Top-level start destination (`US1`, `FR-001`) |
| `TaskListKey` | `data object` | — | Top-level full task list with search/filter/sort (`US2`, `US3`, `FR-002`, `FR-004`) |
| `SettingsKey` | `data object` | — | Top-level settings screen (`US4`, `FR-009`) |
| `TaskDetailKey` | `data class` | `val taskId: String` | Task inspection, status change, edit/delete triggers (`US2`, `FR-003`, `FR-007`, `FR-008`) |
| `TaskFormKey` | `data class` | `val taskId: String? = null` | Create (`taskId == null`) or Edit (`taskId != null`) task form (`US2`, `FR-003`, `FR-006`) |
| `AccountPlaceholderKey` | `data object` | — | Reused Feature 001 Account placeholder reachable from Settings (`US4`, `FR-009`) |
| `SyncStatusPlaceholderKey` | `data object` | — | Reused Feature 001 Sync Status placeholder reachable from Settings (`US4`, `FR-009`) |

*Removed obsolete Feature 001 placeholder keys*: `HomeKey`, `TasksPlaceholderKey`.

---

## 4. Presentation `UiState` & Validation Mapping

### `DashboardUiState` (sealed interface)
- `Loading`
- `Empty`: zero active tasks exist (`totalCount == 0`) — explains how to create the first task (`US1` AC3)
- `Content(summary: DashboardSummaryUiModel)`: displays total/per-status counts and up to 5 upcoming tasks (or an inline "No upcoming due-dated tasks" note when `totalCount > 0` but `upcomingTasks.isEmpty()`)
- `Error(@param:StringRes val messageResId: Int)`: recoverable error with retry trigger (`FR-005`)

### `TaskListUiState` (immutable data class)
| Field | Type | Notes |
|---|---|---|
| `criteria` | `TaskQuery` | Active search text, status filters, priority filters, sort option & direction |
| `isLoading` | `Boolean` | True during initial stream emission |
| `tasks` | `List<TaskListItemUiModel>` | Mapped from Feature 002 `ObserveTasksUseCase` results |
| `errorMessageResId` | `@StringRes Int?` | Non-null on `TaskError` failure (`FR-005`) |
| `hasAnyFilterOrSearch` | `Boolean` | `criteria.searchQuery.isNotBlank() \|\| criteria.statuses.isNotEmpty() \|\| criteria.priorities.isNotEmpty()` — distinguishes `Empty` vs `NoResults` (`FR-005`, Edge Case) |

### `TaskDetailUiState` (sealed interface)
- `Loading`
- `Content(task: TaskDetailUiModel, isUpdatingStatus: Boolean = false, isDeleting: Boolean = false, showDeleteConfirmation: Boolean = false, @param:StringRes val actionErrorResId: Int? = null)`
- `NotFound(@param:StringRes val messageResId: Int)` (handles missing or externally deleted task while open — Edge Case)
- `Error(@param:StringRes val messageResId: Int)`

### `TaskFormUiState` (immutable data class)
| Field | Type | Notes |
|---|---|---|
| `mode` | `TaskFormMode` | `CREATE` or `EDIT(taskId)` |
| `isLoading` | `Boolean` | True while loading existing task in `EDIT` mode |
| `loadErrorResId` | `@StringRes Int?` | Set if `EDIT` target task cannot be loaded or was deleted |
| `title` | `String` | User-entered title (domain enforces trim + `1..120` code points on save) |
| `description` | `String` | User-entered description (domain enforces trim + `0..2000` code points on save) |
| `priority` | `TaskPriority` | Defaults to `TaskPriority.MEDIUM` |
| `status` | `TaskStatus` | Defaults to `TaskStatus.TODO` |
| `dueDate` | `LocalDate?` | Optional calendar date (`YYYY-MM-DD`) |
| `titleError` | `FieldValidationError?` | Mapped from `TaskError.Validation.BlankTitle` / `TitleTooLong` (`FR-006`) |
| `descriptionError` | `FieldValidationError?` | Mapped from `TaskError.Validation.DescriptionTooLong` (`FR-006`) |
| `generalErrorResId` | `@StringRes Int?` | Mapped from non-field `TaskError`s |
| `isSaving` | `Boolean` | Disables duplicate submit while save is in flight |
| `hasUnsavedChanges` | `Boolean` | `true` iff current draft differs from `initialSnapshot` |
| `showDiscardDialog` | `Boolean` | Controls "Discard changes?" confirmation dialog (`FR-006` / Edge Case) |

### `SettingsUiState` (sealed interface)
- `Loading`
- `Content(appInfo: AppInfo, appearanceSummaryResId: Int, accountPlaceholderAvailable: Boolean = false, syncPlaceholderAvailable: Boolean = false)`
- `Error(@param:StringRes val messageResId: Int)`
