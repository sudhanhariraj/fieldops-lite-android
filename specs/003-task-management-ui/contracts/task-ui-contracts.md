# Task Management UI & Domain Contracts (Feature 003)

**Feature**: `003-task-management-ui` | **Date**: 2026-12-18

All Feature 003 screens and ViewModels consume Feature 002's existing domain contracts (`ObserveTasksUseCase`, `ObserveTaskByIdUseCase`, `GetTaskByIdUseCase`, `CreateTaskUseCase`, `UpdateTaskUseCase`, `UpdateTaskStatusUseCase`, `DeleteTaskUseCase`, `TaskValidator`, `TaskQueryEvaluator`) without duplicating persistence, validation, or query logic.

---

## 1. New Pure-Kotlin Domain Contracts

### `OwnerScopeProvider` (`feature/task/domain/repository/OwnerScopeProvider.kt`)
```kotlin
interface OwnerScopeProvider {
    fun observeActiveOwnerScope(): Flow<OwnerScope>
    fun currentOwnerScope(): OwnerScope
}
```
- Feature 003 data binding (`DeviceLocalOwnerScopeProvider`) always emits/returns `OwnerScope.DeviceLocal`.
- Feature 004 replaces this binding with session-aware `OwnerScope` resolution.

### `GetActiveOwnerScopeUseCase` (`feature/task/domain/usecase/GetActiveOwnerScopeUseCase.kt`)
```kotlin
class GetActiveOwnerScopeUseCase @Inject constructor(
    private val ownerScopeProvider: OwnerScopeProvider,
) {
    operator fun invoke(): Flow<OwnerScope> = ownerScopeProvider.observeActiveOwnerScope()
    fun current(): OwnerScope = ownerScopeProvider.currentOwnerScope()
}
```

### `ObserveDashboardSummaryUseCase` (`feature/task/domain/usecase/ObserveDashboardSummaryUseCase.kt`)
```kotlin
class ObserveDashboardSummaryUseCase @Inject constructor(
    private val observeTasksUseCase: ObserveTasksUseCase,
    private val taskQueryEvaluator: TaskQueryEvaluator,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<AppOutcome<DashboardSummary, TaskError>>
}
```
Contract guarantees:
- Calls `observeTasksUseCase(ownerScope, TaskQuery())` as the sole source of tasks.
- Computes `totalCount`, `todoCount`, `inProgressCount`, `completedCount` directly from the emitted list.
- Evaluates upcoming tasks via `taskQueryEvaluator.evaluate(tasks, UPCOMING_QUERY, ownerScope)` where `UPCOMING_QUERY = TaskQuery(statuses = setOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS), sortBy = TaskSortOption.DUE_DATE, sortDirection = SortDirection.ASCENDING)`, keeping only `task.dueDate != null`, capping to `5` items, and flagging `isOverdue = task.dueDate.isBefore(LocalDate.ofInstant(timeProvider.now(), zoneId))`.

### `AppInfoRepository` & `GetAppInfoUseCase` (`feature/settings/domain/`)
```kotlin
interface AppInfoRepository {
    suspend fun getAppInfo(): AppOutcome<AppInfo, SettingsError>
}

class GetAppInfoUseCase @Inject constructor(
    private val repository: AppInfoRepository,
) {
    suspend operator fun invoke(): AppOutcome<AppInfo, SettingsError> = repository.getAppInfo()
}
```

---

## 2. Presentation `UiEvent` & `Effect` Contracts

### Dashboard (`feature/task/presentation/dashboard/`)
- `DashboardUiEvent`: `Retry`, `CreateTaskClicked`, `ViewAllTasksClicked`, `OpenTaskClicked(taskId: String)`
- `DashboardEffect`: `NavigateToCreateTask`, `NavigateToTaskList`, `NavigateToTaskDetail(taskId: String)`

### Task List (`feature/task/presentation/list/`)
- `TaskListUiEvent`:
  - `SearchQueryChanged(query: String)`
  - `ToggleStatusFilter(status: TaskStatus)`
  - `TogglePriorityFilter(priority: TaskPriority)`
  - `SelectSort(sortBy: TaskSortOption, sortDirection: SortDirection?)`
  - `ClearCriteria`
  - `Retry`
  - `OpenTaskClicked(taskId: String)`
  - `CreateTaskClicked`
  - `ChangeTaskStatus(taskId: String, newStatus: TaskStatus)`
- `TaskListEffect`: `NavigateToTaskDetail(taskId: String)`, `NavigateToCreateTask`, `ShowMessage(@param:StringRes val messageResId: Int)`

### Task Detail (`feature/task/presentation/detail/`)
- `TaskDetailUiEvent`:
  - `Retry`, `NavigateBackClicked`, `EditClicked`
  - `ChangeStatus(newStatus: TaskStatus)`
  - `RequestDelete`, `DismissDeleteConfirmation`, `ConfirmDelete`
  - `DismissActionError`
- `TaskDetailEffect`: `NavigateBack`, `NavigateToEdit(taskId: String)`, `DeletedAndNavigateBack`

### Task Form (`feature/task/presentation/form/`)
- `TaskFormUiEvent`:
  - `TitleChanged(title: String)`
  - `DescriptionChanged(description: String)`
  - `PriorityChanged(priority: TaskPriority)`
  - `StatusChanged(status: TaskStatus)`
  - `DueDateChanged(dueDate: LocalDate?)`
  - `SaveClicked`
  - `RequestNavigateBack`
  - `DismissDiscardDialog`
  - `ConfirmDiscardAndNavigateBack`
  - `RetryLoad`
- `TaskFormEffect`: `SavedAndNavigateBack(taskId: String)`, `NavigateBack`

### Settings (`feature/settings/presentation/`)
- `SettingsUiEvent`: `Retry`, `OpenAccountPlaceholder`, `OpenSyncStatusPlaceholder`
- `SettingsEffect`: `NavigateToAccountPlaceholder`, `NavigateToSyncStatusPlaceholder`

---

## 3. Navigation 3 Shell Contract (`navigation/`)

- `MainNavigation` owns `NavigationState` (`startRoute = DashboardKey`, `topLevelRoutes = setOf(DashboardKey, TaskListKey, SettingsKey)`) backed by `rememberNavBackStack` per top-level destination and `rememberNavKey` for active tab selection.
- `TopLevelAppShell` renders `NavigationBar` when `maxWidth < FieldOpsDimens.ExpandedWidthBreakpoint` (`600.dp`) and `NavigationRail` when `maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint`, visible only when the active destination is a top-level route (`DashboardKey`, `TaskListKey`, `SettingsKey`).
- `NavDisplay` uses `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`, plus `hiltViewModel<..., Factory>(creationCallback = ...)` for keyed routes (`TaskDetailKey`, `TaskFormKey`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey`).
- Unknown `NavKey` entries still route to Feature 001's `UnavailableDestinationScreen` fallback with retry and return-to-dashboard (`DashboardKey`).
