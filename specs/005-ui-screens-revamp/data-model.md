# Data Model & Presentation Contracts: Feature 005

> Zero database/Room entity changes or Firebase changes. All additions below are additive domain/presentation state fields preserving backward defaults where existing tests construct models.

## Domain Model Update

### `DashboardSummary` (`feature/task/domain/model/DashboardSummary.kt`)
- Existing fields preserved:
  - `totalCount: Int`
  - `todoCount: Int`
  - `inProgressCount: Int`
  - `completedCount: Int`
  - `upcomingTasks: List<UpcomingTaskItem>`
- Added field:
  - `overdueCount: Int = 0` — total count of active tasks (`status != TaskStatus.COMPLETED`) whose `dueDate` is strictly before `today` (computed by `ObserveDashboardSummaryUseCase` using injected `TimeProvider`).
  - Constraint: `0 <= overdueCount <= (todoCount + inProgressCount)`.

## Presentation Models, States & Events

### Shared Status Helper (`feature/task/presentation/mapper/TaskUiMappers.kt`)
- `fun TaskStatus.nextQuickStatus(): TaskStatus`:
  - `TaskStatus.TODO` -> `TaskStatus.IN_PROGRESS`
  - `TaskStatus.IN_PROGRESS` -> `TaskStatus.COMPLETED`
  - `TaskStatus.COMPLETED` -> `TaskStatus.TODO`

### Dashboard (`feature/task/presentation/dashboard/DashboardContract.kt`)
- `DashboardSummaryUiModel`:
  - Added `val overdueCount: Int = 0` mapped from `DashboardSummary.overdueCount`.
- `DashboardUiEvent`:
  - Added `data class ChangeTaskStatus(val taskId: String, val newStatus: TaskStatus) : DashboardUiEvent`.
- `DashboardEffect`:
  - Added `data class ShowMessage(@param:StringRes val messageResId: Int) : DashboardEffect` (surfaces storage failure via snackbar when quick-status toggle fails).

### Task Detail (`feature/task/presentation/detail/TaskDetailContract.kt`)
- `TaskDetailUiModel`:
  - Added `val isOverdue: Boolean = false`.
- Mapping `Task.toDetailUiModel(isOverdue: Boolean = false)`:
  - `TaskDetailViewModel` computes `isOverdue = task.status != TaskStatus.COMPLETED && task.dueDate?.isBefore(today) == true` using injected `TimeProvider`.

### Task Form (`feature/task/presentation/form/TaskFormContract.kt`)
- `TaskFormUiState`:
  - Added `val referenceDate: LocalDate = LocalDate.now()` supplied by `TaskFormViewModel` via injected `TimeProvider` (default fallback used only for previews / default object creation).
  - Drives quick due-date options:
    - `Today`: `uiState.referenceDate`
    - `Tomorrow`: `uiState.referenceDate.plusDays(1)`
    - `Next week`: `uiState.referenceDate.plusDays(7)`
    - `Pick date`: opens Material `DatePickerDialog`
    - `Clear`: visible when `uiState.dueDate != null`, dispatches `TaskFormUiEvent.DueDateChanged(null)`.

### Task List, Settings & Placeholders
- No new state/event fields needed in `TaskListUiState`, `SettingsUiState`, or `PlaceholderDestinationUiState`; layout, visual hierarchy, sort order visibility, and `FieldOpsSectionCard` / tonal styling are revamped purely in presentation UI components and `TaskListScreen` already connects `ChangeTaskStatus`.
