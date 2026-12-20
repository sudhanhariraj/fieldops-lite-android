# Feature Specification: Task Management Experience

**Feature Branch**: `feature/003-task-management-ui` (branched from `feature/002-domain-local-persistence`)
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Give users a complete, accessible local task management experience over the task capabilities defined in Feature 002.

## Clarifications

### Session 2026-12-18

- Q: Which branch should `feature/003-task-management-ui` be based on given Feature 003 depends on Feature 002? → A: Branch `feature/003-task-management-ui` from `feature/002-domain-local-persistence` now and handle integration with `main` after Feature 002 merges.
- Q: How should Feature 003 integrate with Feature 001's placeholder `HomeScreen` shell and top-level navigation? → A: Replace the Feature 001 placeholder `HomeScreen` shell with **Dashboard** as the start screen, using adaptive top-level navigation (`NavigationBar` on compact screens, `NavigationRail` on expanded screens) between **Dashboard**, **Tasks**, and **Settings**, moving Account and Sync Status placeholders into Settings without duplicating navigation destinations.
- Q: Which tasks belong in the Dashboard "Upcoming tasks" preview? → A: Show incomplete (`TODO` and `IN_PROGRESS`) tasks that have a due date, sorted by earliest due date, including overdue tasks clearly identified as overdue, limited to the top 5 with navigation to the complete task list; exclude `COMPLETED` tasks and tasks without due dates.
- Q: How should unsaved input be handled when navigating away from Create or Edit Task? → A: Show a "Discard changes?" confirmation dialog when there are unsaved changes, with explicit options to stay and continue editing or discard changes and leave; do not show the dialog when there are no unsaved changes.
- Q: How should the Settings appearance entry behave? → A: Show a read-only Appearance entry displaying "Follows system theme" without introducing a theme picker or persisting appearance preferences in Feature 003.

## User Scenarios & Testing

### User Story 1 - Review my workload (Priority: P1)

As a user, I can open a dashboard and understand my task workload and what is coming up.

**Why this priority**: The dashboard is the primary entry point into task work.

**Independent Test**: Provide a known task set and verify dashboard totals, status counts, upcoming tasks, and the quick-create action.

**Acceptance Scenarios**:

1. **Given** tasks across all supported statuses, **When** I open the dashboard, **Then** total and per-status counts match the task set.
2. **Given** tasks with and without due dates across statuses, **When** I review upcoming tasks on the dashboard, **Then** up to 5 incomplete (`TODO` and `IN_PROGRESS`) tasks with due dates are shown in earliest-due-date order with overdue tasks clearly marked, excluding completed tasks and tasks without due dates, alongside navigation to the full task list.
3. **Given** no tasks, **When** I open the dashboard, **Then** an empty state explains how to create the first task.

### User Story 2 - Create and maintain tasks (Priority: P1)

As a user, I can create, view, edit, change status, and delete a task through the app.

**Why this priority**: These are the core task actions users need to manage their work.

**Independent Test**: Complete a create-to-details-to-edit-to-delete journey and verify saved values and resulting list state.

**Acceptance Scenarios**:

1. **Given** valid task details, **When** I save a new task, **Then** it appears in the task list and its details can be opened.
2. **Given** an existing task, **When** I edit and save it, **Then** its details and list summary show the saved values.
3. **Given** an existing task, **When** I change its status, **Then** the dashboard and list reflect the new status.
4. **Given** a task, **When** I choose delete, **Then** the app requests confirmation and removes it after confirmation.

### User Story 3 - Find a task (Priority: P2)

As a user, I can search, filter, and sort my tasks to find relevant work.

**Why this priority**: Discovery makes the task collection useful beyond a small number of tasks.

**Independent Test**: Use a representative task set and verify combined query behavior, no-result states, and clearing criteria.

**Acceptance Scenarios**:

1. **Given** tasks with distinct text, **When** I search by title or description, **Then** matching tasks are shown.
2. **Given** status and priority filters, **When** I apply them, **Then** only tasks satisfying the selected filters are shown.
3. **Given** a sort selection, **When** I apply it, **Then** results follow the selected creation, due-date, or priority order.
4. **Given** no matching tasks, **When** results update, **Then** a clear no-results state and a way to adjust criteria are shown.

### User Story 4 - Adjust app settings (Priority: P3)

As a user, I can review basic app settings, account placeholder information, and synchronization status placeholders while those capabilities are being delivered.

**Why this priority**: A settings entry point gives the app a consistent place for cross-feature information.

**Independent Test**: Open settings and verify appearance, account placeholder, sync placeholder, and app information sections are understandable and do not imply unavailable functionality is complete.

**Acceptance Scenarios**:

1. **Given** authentication and synchronization are not yet available, **When** I open settings, **Then** a read-only Appearance entry shows "Follows system theme", application information is displayed, and Account and Sync Status placeholders are clearly marked as unavailable/not configured.

## Requirements

### Functional Requirements

- **FR-001**: The app MUST start on the Dashboard with adaptive top-level navigation (`NavigationBar` on compact screens, `NavigationRail` on expanded screens) across **Dashboard**, **Tasks**, and **Settings** (replacing the Feature 001 placeholder `HomeScreen` shell without duplicating destinations), and the Dashboard MUST display total task count, counts by `TODO`/`IN_PROGRESS`/`COMPLETED` status, up to 5 upcoming incomplete (`TODO`/`IN_PROGRESS`) tasks with due dates ordered earliest-first (clearly marking overdue tasks and excluding `COMPLETED` or undated tasks), navigation to the full task list, and a quick task-creation action.
- **FR-002**: The app MUST provide a task list that updates reactively when the underlying task collection changes.
- **FR-003**: Users MUST be able to create, open, edit, change status, and delete tasks through the UI.
- **FR-004**: The app MUST expose title and description search, status and priority filters, and sorting by creation date, due date, and priority.
- **FR-005**: The app MUST distinguish loading, content, empty, no-results, and recoverable error states where applicable.
- **FR-006**: The app MUST validate task entry using Feature 002's domain validation rules, present actionable, understandable validation messages, and prompt with a "Discard changes?" confirmation dialog (with explicit stay vs. discard actions) only when navigating away with unsaved form changes.
- **FR-007**: The app MUST ask for confirmation before deleting a task.
- **FR-008**: Task details MUST show title, description, status, priority, due date, created date, and last-updated date.
- **FR-009**: Settings MUST provide a read-only Appearance entry displaying "Follows system theme" (no theme picker or persisted preference in Feature 003), clearly marked Account and Sync Status placeholders hosted inside Settings until Features 004–006 exist, and application information.
- **FR-010**: All task reads, queries, validation, and mutations MUST go strictly through Feature 002's domain use cases and repository contracts (`OwnerScope.DeviceLocal` until Feature 004); the UI and ViewModels MUST NOT create a second source of truth, duplicate domain validation/query logic, or directly access persistence or remote services.
- **FR-011**: Interactive controls MUST be operable with assistive technology, have accessible names, meet minimum touch target guidance (`>= 48dp`), and remain usable at enlarged font sizes and adaptive window sizes.

### Edge Cases

- Empty collection versus a search with no matching results.
- Rapidly changing search/filter criteria.
- Navigation away with unsaved form input.
- Deletion canceled by the user.
- Missing due date and long task text on narrow or expanded windows.
- Task data changes while details are open.

### Key Entities

- **Dashboard summary**: Aggregate counts and upcoming task summaries.
- **Task form**: User input and validation state for creating or editing a task.
- **Task list criteria**: Search text, filters, and sort selection.

## Success Criteria

### Measurable Outcomes

- **SC-001**: The primary create, inspect, edit, status-change, and delete journeys can each be completed through the UI and verified against persisted task state, including delete confirmation (`FR-007`) and unsaved-changes discard confirmation (`FR-006`).
- **SC-002**: Dashboard counts match the underlying task set for every supported status, and the upcoming preview shows at most 5 due-dated incomplete tasks ordered earliest-first with overdue tasks clearly marked.
- **SC-003**: Search, filters, and sort selections produce the exact same results as Feature 002's domain task query (`ObserveTasksUseCase` / `TaskQueryEvaluator`) for the same criteria.
- **SC-004**: Critical screens (Dashboard, Task List, Task Detail, Task Form, Settings) have automated UI coverage for content, empty/no-results, and error or validation states, plus adaptive compact/expanded navigation verification.
- **SC-005**: All new screens have light and dark previews (plus large-font / expanded previews for key screens) and pass accessibility checks for primary controls.

## Assumptions

- Task semantics, validation rules, and query/sort semantics are defined by Feature 002; Feature 003 consumes them directly via `ObserveTasksUseCase`, `ObserveTaskByIdUseCase`, `GetTaskByIdUseCase`, `CreateTaskUseCase`, `UpdateTaskUseCase`, `UpdateTaskStatusUseCase`, and `DeleteTaskUseCase` under `OwnerScope.DeviceLocal` until Feature 004 introduces account sessions.
- Settings placeholders (Account and Sync Status) are temporary and must not imply that account or remote sync is active.
- UI appearance follows the system (read-only "Follows system theme" entry in Settings) until a later approved preference requirement is introduced.

## Dependencies

- Depends on Features 001 and 002.
- Unblocks account lifecycle integration in Feature 004.

## Explicit Exclusions

- Authentication, remote task access, synchronization controls, collaboration, and analytics.
