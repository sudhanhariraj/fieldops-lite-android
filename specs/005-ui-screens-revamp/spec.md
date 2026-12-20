# Feature Specification: Modern UI Revamp for Core Screens

**Feature Branch**: `feature/005-ui-screens-revamp`
**Created**: 2026-12-20
**Status**: Clarified
**Input**: User description: "Modern UI revamp for core screens (Feature 005) applying the Feature 004 Cobalt-Blue Material 3 design system across Dashboard, Task List, Task Detail, Task Form, Settings, and Placeholder screens: (1) Dashboard with concise greeting/top bar, 2x2 tonal workload KPI cards with tabular counts, subtle urgent Overdue highlight strip, recent tasks using shadowless TaskSummaryCard with 1-tap quick-status toggle, and modern FAB; (2) Task List with embedded pill search field, unclipped horizontal filter chips, an explicit visible sort-order control (with clear ordering options and active indicator), hidden scrollbar chrome, and 1-tap quick-status cards; (3) Task Detail with grouped tonal metadata card, direct status switcher control, and accessible edit/delete actions; (4) Task Form with borderless softly filled inputs directly on the canvas, 1-tap quick due-date chips (Today, Tomorrow, Next week, Pick date plus clear), connected button groups for Priority and Status, and keyboard-aware sticky Save task bottom action; and (5) Settings & Placeholders updated with grouped FieldOpsSectionCard layout and modern Cobalt-Blue styling across compact/expanded widths and light/dark themes."

## Clarifications

### Session 2026-12-20

- Q: How should tapping the 1-tap quick-status toggle on Dashboard and Task List task cards advance a task's status? -> A: Cycle forward on each tap: `To do` -> `In progress` -> `Completed` -> `To do`, persisting immediately and announcing/reporting storage errors if the update fails.
- Q: When does the Dashboard show the urgent Overdue highlight strip and what happens when tapped? -> A: Show the subtle urgent Overdue strip only when at least one incomplete task has a due date earlier than today (`overdueCount > 0`), displaying the overdue count and opening the Tasks view when tapped.
- Q: What quick due-date options appear on the Task Form alongside the calendar picker? -> A: Show 1-tap quick due-date options for `Today`, `Tomorrow`, and `Next week` (+7 days) plus `Pick date` to open the calendar picker, and display a `Clear` option whenever a due date is selected.
- Q: How should the Task List surface sorting and scrolling? -> A: Keep scrollbars hidden across the filter row and task grid while displaying an explicit visible sort-order control showing the currently active sort option and direction, plus a clear active checkmark inside the sort menu.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Scan workload urgency and advance tasks directly from Dashboard (Priority: P1)

As a field worker opening the app, I want a calm, scannable Dashboard with a concise header, tabular 2x2 workload KPI cards, an urgent highlight strip only when tasks are overdue, and upcoming task cards whose status I can advance in one tap, so I can understand today's priorities and start work within seconds.

**Why this priority**: The Dashboard is the landing experience for every shift and connects immediate situational awareness directly to task action.

**Independent Test**: Render and interact with Dashboard states (loading, empty, error, and populated content with/without overdue tasks) across compact/expanded widths and light/dark themes, verifying KPI counts, overdue highlight strip visibility and tap navigation, upcoming task quick-status toggle, and primary task creation action.

**Acceptance Scenarios**:

1. **Given** active tasks exist including at least one incomplete overdue task, **When** the Dashboard renders, **Then** a subtle urgent Overdue highlight strip displays the overdue task count and tapping it navigates to the Tasks view.
2. **Given** active tasks exist with zero overdue items, **When** the Dashboard renders, **Then** the urgent Overdue highlight strip is omitted while the 2x2 tonal workload summary tiles display tabular counts for Total, To do, In progress, and Completed tasks.
3. **Given** upcoming tasks appear on the Dashboard, **When** the field worker taps a task card's quick-status indicator, **Then** the task advances to its next status without navigating away and reflects the updated counts immediately.

---

### User Story 2 - Search, filter cleanly, verify sort order, and update tasks on Task List (Priority: P1)

As a field worker managing my queue, I want a clean Task List with an embedded pill search field, unclipped horizontal filter chips, an explicit visible sort-order selector with active indicator, no distracting visible scrollbars, and 1-tap quick-status cards, so I can find the right work order rapidly in any lighting or screen size.

**Why this priority**: Finding and triaging tasks in the field is the highest-frequency workflow in the application.

**Independent Test**: Exercise search input/clear, horizontal filter chips (status and priority), explicit sort-order selection and active indicator updates, quick-status card toggles, empty/no-results recovery, and error retry across phone and tablet layouts.

**Acceptance Scenarios**:

1. **Given** the Task List displays tasks, **When** the worker scrolls or inspects the filter strip and task list, **Then** filter chips extend cleanly to horizontal screen edges without visual clipping and no persistent scrollbar chrome obscures content.
2. **Given** a sort order is active, **When** viewing or opening the sort control, **Then** the active sort label is clearly shown on the trigger button and marked as active inside the available ordering options (`Newest created`, `Oldest created`, `Due date (earliest)`, `Due date (latest)`, `Priority (high to low)`, `Priority (low to high)`).
3. **Given** a task card is displayed in the Task List, **When** the worker taps the card's status indicator, **Then** the status advances along `To do` -> `In progress` -> `Completed` -> `To do`; when tapping the card body, it opens Task Detail.

---

### User Story 3 - Capture and edit tasks rapidly with the revamped Task Form (Priority: P1)

As a field worker entering tasks on-site, I want softly filled borderless text inputs directly on the canvas, 1-tap quick due-date options (`Today`, `Tomorrow`, `Next week`, `Pick date`, plus `Clear`), connected segmented selectors for Priority and Status, and a sticky bottom `Save task` bar that rises cleanly above the keyboard, so creating or editing tasks is fast and one-handed.

**Why this priority**: Fast, low-friction task capture while holding tools or wearing gloves directly improves field data completeness.

**Independent Test**: Open Create and Edit modes, enter title/description, verify validation feedback on borderless soft inputs, tap `Today` / `Tomorrow` / `Next week` / `Pick date` / `Clear`, select Priority and Status connected segments, verify sticky bottom Save bar visibility above keyboard insets, and confirm unsaved-change discard protection.

**Acceptance Scenarios**:

1. **Given** the worker opens the Task Form, **When** choosing a due date, **Then** `Today`, `Tomorrow`, and `Next week` set the corresponding date in one tap, `Pick date` opens the calendar dialog, and `Clear` removes the date once set.
2. **Given** the worker focuses title or description inputs with the soft keyboard visible, **When** typing or reviewing the form, **Then** inputs show softly filled tonal containers without harsh box outlines and the sticky `Save task` action stays reachable above the keyboard.
3. **Given** the worker edits Priority or Status, **When** tapping any option in the connected button groups, **Then** the chosen option becomes selected and triggers dirty-state tracking for unsaved changes.

---

### User Story 4 - Inspect details and switch status smoothly on Task Detail (Priority: P2)

As a field worker reviewing a specific task, I want a grouped tonal detail card showing title, clear status/priority/overdue pills, description, schedule dates, a direct connected status switcher, and accessible Edit/Delete actions, so I can inspect context and update progress without entering full edit mode.

**Why this priority**: Separating read/quick-status triage from full form editing keeps task review focused and safe against accidental text changes.

**Independent Test**: Render Task Detail across Loading, Content (with overdue and non-overdue items), NotFound, Error, action-error banner, and delete-confirmation states, verifying status switching, Edit navigation, and Delete confirmation.

**Acceptance Scenarios**:

1. **Given** an incomplete overdue task is opened in Task Detail, **When** content renders, **Then** an Overdue indicator appears alongside Status and Priority pills in the grouped tonal summary card, together with description, priority, due date, created time, and last updated time.
2. **Given** the worker taps a different status in the connected status switcher, **When** the update succeeds, **Then** the active segment and status pill update immediately while preventing duplicate submissions while saving.
3. **Given** the worker taps `Edit` or `Delete`, **When** interacting with the action row, **Then** `Edit` opens the pre-populated Task Form and `Delete` presents a confirmation dialog before deleting.

---

### User Story 5 - Browse cohesive Settings and Placeholder screens (Priority: P2)

As a field worker navigating Settings or placeholder destinations, I want grouped shadowless tonal cards for Appearance, Account, Synchronization, and Application Information, plus cohesive Cobalt-Blue styling on Account, Sync Status, and Unavailable fallback screens across narrow and wide layouts.

**Why this priority**: Updating every remaining screen eliminates visual jarring transitions when moving between core task flows and settings/secondary routes.

**Independent Test**: Render Settings (Loading, Content, Error) and Placeholder/Unavailable screens (Loading, Content, Unavailable) across compact/expanded widths, light/dark themes, and `1.5f` font scale, verifying card grouping, clear `Unavailable` status labeling, and working back/return actions.

**Acceptance Scenarios**:

1. **Given** the worker opens Settings, **When** content loads, **Then** Appearance, Account placeholder, Synchronization placeholder, and Application Information appear inside grouped tonal section cards with consistent Cobalt-Blue icons and accessible touch targets.
2. **Given** the worker opens Account, Sync Status, or Unavailable destinations, **When** content renders, **Then** each screen uses the unified tonal card container, Foundation Placeholder / status badge styling, and full-width or side-by-side adaptive actions matching the core app visual language.

---

### Edge Cases

- Enlarged accessibility font scaling (`1.5f`–`2.0f`) on Dashboard 2x2 KPI tiles, overdue banner text, Task List sort/filter pills, Task Detail connected segments, Task Form quick date chips, and sticky bottom Save CTA without truncation or overlapping touch targets.
- Soft keyboard open on narrow screens during Task Form entry must not hide the focused text field or trap the sticky `Save task` bar off-screen.
- Tasks without due dates vs. overdue tasks (date < today and status != `Completed`) vs. completed past-due tasks (never marked Overdue).
- Rapid tapping of quick-status toggle indicators across Dashboard and Task List when a storage write succeeds or fails (error snackbar feedback without visual corruption).
- Landscape / expanded screens (`>= 600dp` width): single-row 4-column Dashboard KPI layout, multi-column Task List grid, and centered readable form/detail/settings width (`<= 840dp`).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The Dashboard screen MUST present a concise top bar with offline-ready indicator, a 2x2 (compact) / 4-column (expanded) tonal workload KPI grid with tabular counts (`Total`, `To do`, `In progress`, `Completed`), a subtle urgent Overdue highlight strip displayed only when `overdueCount > 0` that navigates to Tasks when tapped, upcoming tasks using shadowless `TaskSummaryCard` with interactive 1-tap quick-status toggle (`To do` -> `In progress` -> `Completed` -> `To do`), and an accessible `New task` floating action button.
- **FR-002**: The Dashboard state holder MUST expose `overdueCount` computed via the existing task query / dashboard summary use case and MUST handle quick-status toggle actions (`ChangeTaskStatus`) plus failure feedback without calling repositories directly from presentation UI.
- **FR-003**: The Task List screen MUST present an embedded tonal pill search bar (`surfaceContainerHigh` without harsh rectangular outlines and with one-tap clear button when non-empty), an edge-to-edge unclipped horizontal filter chip row for status and priority, an explicit visible sort-order selector displaying active sort label + direction with an active selection indicator inside the menu, no visible scrollbar chrome, and 1-tap quick-status toggles on every `TaskSummaryCard`.
- **FR-004**: The Task Detail screen MUST present a grouped shadowless tonal metadata card (`FieldOpsSectionCard`) showing title, status/priority/overdue pills (showing `Overdue` when incomplete and past due), structured description and schedule/timestamp rows, a direct connected segmented status switcher, accessible `Edit` and destructive `Delete` actions with confirmation, and recoverable `Loading`, `NotFound`, `Error`, and inline action-error states.
- **FR-005**: The Task Form screen MUST use softly filled borderless text fields (`surfaceContainerLow` tonal fill with transparent indicator borders directly on the canvas), 1-tap quick due-date chips (`Today`, `Tomorrow`, `Next week`, `Pick date`, plus `Clear` when a due date is set), connected segmented button groups for `Priority` (`Low`, `Medium`, `High`) and `Status` (`To do`, `In progress`, `Completed`), and a sticky bottom `Save task` action bar anchored above keyboard and navigation insets.
- **FR-006**: The Task Form state holder MUST expose a deterministic reference date supplied through injected time services so quick due-date actions (`Today`, `Tomorrow`, `Next week`) remain testable across unit and UI tests without reading the wall clock during UI composition.
- **FR-007**: The Settings screen and Placeholder/Unavailable screens (`AccountPlaceholderScreen`, `SyncStatusPlaceholderScreen`, `UnavailableDestinationScreen`) MUST adopt shadowless `FieldOpsSectionCard` grouping, Cobalt-Blue tonal icon containers, consistent unavailable/placeholder badges, and adaptive compact/expanded action layouts.
- **FR-008**: Every updated screen MUST maintain existing functional guarantees (Navigation 3 routing, unsaved-changes discard prompt, inline validation errors, empty/no-results/error recovery, `>= 48dp` minimum touch targets, non-decorative icon content descriptions, edge-to-edge insets, light/dark/large-font/expanded Compose previews, and strict Clean Architecture boundaries).
- **FR-009**: The project feature tracker ([specs/README.md](../README.md)) MUST be updated on the feature branch once implementation and verification complete to reflect Feature `005` status ahead of PR review.

### Key Entities *(include if feature involves data)*

- **Dashboard Summary (`DashboardSummary` / `DashboardSummaryUiModel`)**: Extends existing workload summary metrics with `overdueCount` representing the total number of incomplete tasks whose due date precedes today.
- **Task Form Reference Date (`TaskFormUiState.referenceDate`)**: Today's calendar date resolved by the ViewModel from injected `TimeProvider` for consistent 1-tap quick-date chip selection (`Today`, `Tomorrow`, `Next week`).
- **Task Detail Overdue Flag (`TaskDetailUiModel.isOverdue`)**: Derived boolean indicating whether an inspected task is incomplete and past its calendar due date.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of revamped core screens (Dashboard, Task List, Task Detail, Task Form, Settings, Placeholders/Unavailable) use shared Feature `004` Cobalt-Blue tonal tokens, shadowless `FieldOpsSectionCard` / `TaskSummaryCard` primitives, and adaptive layouts with zero harsh rectangular card borders or legacy flat headers.
- **SC-002**: Automated unit tests cover all updated ViewModel and use-case behaviors (`DashboardSummary.overdueCount`, Dashboard `ChangeTaskStatus` success/error, Task Detail `isOverdue`, Task Form `referenceDate` & quick due-date behavior, and `nextQuickStatus()` cycling).
- **SC-003**: Automated Compose UI tests and Navigation end-to-end tests verify all interactive controls on every revamped screen across compact and expanded layouts without regressions to Features `001`–`004`.
- **SC-004**: Full Gradle quality gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`) and `connectedDebugAndroidTest` plus live emulator visual inspection pass 100% after the final edit.

## Assumptions

- Design tokens, theme typography/shapes, `FieldOpsTopAppBar`, `FieldOpsSectionCard`, `TopLevelNavigationShell`, and `TaskSummaryCard` from Feature `004` already exist on `main` and are reused directly, adding only minor shared helpers/resources if needed inside existing dependencies.
- Zero new third-party dependencies, Room schema changes, or Navigation 3 route key changes are introduced; all existing Navigation 3 routes and domain task rules remain unchanged.
- All user-visible copy lives cleanly in `strings.xml` and icons use local vector drawables.
