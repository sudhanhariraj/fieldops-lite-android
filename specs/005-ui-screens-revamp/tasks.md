---

description: "Actionable TDD tasks for Feature 005 — Modern UI Revamp for Core Screens"
---

# Tasks: Modern UI Revamp for Core Screens

**Input**: Design documents from `specs/005-ui-screens-revamp/`
**Prerequisites**: `spec.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`
**Tests**: Mandatory TDD (Red -> Green -> Refactor) per `.specify/memory/constitution.md` Principle II and `AGENTS.md` §11. Every behavior change is preceded by a failing test named with `FR-xxx` / `USx`.

## Phase 1: Setup & Shared Visual Resources

**Purpose**: Prepare vector icons, dimens, and string resources required across the revamped screens with zero external dependency additions (`FR-008`, `V`).

- [x] T001 Add Material vector drawables (`ic_palette.xml`, `ic_person.xml`, `ic_sync.xml`, `ic_info.xml`, `ic_schedule.xml`) in `app/src/main/res/drawable/` and update shared layout dimension tokens in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Dimens.kt`
- [x] T002 Add user-visible UI strings and accessibility descriptions for Dashboard overdue highlight strip, Task List active sort label/results count, Task Form quick due dates, and Settings icons (`FR-001`–`FR-008`) in `app/src/main/res/values/strings.xml`

---

## Phase 2: Foundational Shared Helpers & Segmented Control (`FR-001`–`FR-008`)

**Purpose**: Build shared pure-Kotlin quick-status progression helper and reusable Material 3 segmented button selector used across multiple screens before user-story implementation.

- [x] T003 [P] **Red/Test** (`FR-001`, `FR-003`): Add unit test verifying `TaskStatus.nextQuickStatus()` progression (`TODO -> IN_PROGRESS -> COMPLETED -> TODO`) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/mapper/TaskUiMappersTest.kt`
- [x] T004 [P] **Red/Test** (`FR-004`, `FR-005`): Add Compose UI test for `FieldOpsSegmentedSelector` verifying connected selection rendering, `>= 48dp` height, and click callback in `app/src/androidTest/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChromeTest.kt`
- [x] T005 **Green/Implement** (`FR-001`, `FR-003`): Implement `TaskStatus.nextQuickStatus()` helper per `data-model.md` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/mapper/TaskUiMappers.kt`
- [x] T006 **Green/Implement** (`FR-004`, `FR-005`): Implement reusable `FieldOpsSegmentedSelector` using Material 3 `SingleChoiceSegmentedButtonRow` in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChrome.kt`

---

## Phase 3: User Story 1 — Revamped Dashboard with KPI Grid, Overdue Strip & Quick-Status Cards (Priority: P1) 🎯 MVP

**Goal**: Surface workload KPIs with tabular counts, overdue urgency strip when `overdueCount > 0`, and 1-tap quick-status updates on upcoming Dashboard task cards (`FR-001`, `FR-002`, `US1`).

**Independent Test**: Unit tests for `ObserveDashboardSummaryUseCase` & `DashboardViewModel`, plus `DashboardScreenTest` covering Loading, Empty, Content (with/without overdue), Error, quick-status toggle, dark mode, `2.0f` font scale, and expanded layout.

### Tests for User Story 1 (Red First)

- [x] T007 [P] [US1] **Red/Test** (`FR-002`, `US1`): Add test verifying `DashboardSummary.overdueCount` counts all incomplete overdue tasks (including when more than 5 upcoming tasks exist and excluding completed past-due items) in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCaseTest.kt`
- [x] T008 [P] [US1] **Red/Test** (`FR-002`, `US1`): Add ViewModel tests verifying `DashboardSummaryUiModel.overdueCount` mapping and `DashboardUiEvent.ChangeTaskStatus` status update + storage failure snackbar effect in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardViewModelTest.kt`
- [x] T009 [P] [US1] **Red/Test** (`FR-001`, `US1`): Add Compose UI tests verifying Dashboard 2x2 KPI grid, conditional Overdue highlight strip (visible + clickable when `overdueCount > 0`, hidden when `overdueCount == 0`), and 1-tap quick-status indicator toggle in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardScreenTest.kt`

### Implementation for User Story 1

- [x] T010 [US1] Add `overdueCount` per `data-model.md` (`DashboardSummary.overdueCount`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/model/DashboardSummary.kt` and compute it in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCase.kt`
- [x] T011 [US1] Extend `DashboardContract.kt` (`DashboardSummaryUiModel.overdueCount`, `DashboardUiEvent.ChangeTaskStatus`, `DashboardEffect.ShowMessage`) and inject `UpdateTaskStatusUseCase` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardViewModel.kt`
- [x] T012 [US1] Revamp `DashboardScreen.kt` (snackbar host, tonal 2x2/4-col KPI tiles with icon accent & tabular numerals, subtle urgent Overdue highlight strip, shadowless `TaskSummaryCard` with `onStatusToggle`, modern rounded FAB, light/dark/large-font/expanded previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/dashboard/DashboardScreen.kt`

---

## Phase 4: User Story 2 — Revamped Task List with Pill Search, Unclipped Filters & Explicit Sort Control (Priority: P1)

**Goal**: Deliver clean embedded pill search, unclipped horizontal filter chips, explicit visible sort selector with active checkmark, hidden scrollbar chrome, and 1-tap quick-status toggle (`FR-003`, `FR-008`, `US2`).

**Independent Test**: `TaskListScreenTest` verifying pill search/clear, unclipped status/priority chips, explicit active sort label & menu checkmark selection, quick-status indicator toggle, no-results, empty, and dark/large-font rendering.

### Tests for User Story 2 (Red First)

- [x] T013 [US2] **Red/Test** (`FR-003`, `US2`): Add Compose UI tests verifying embedded pill search bar + clear button, explicit sort trigger + menu selection (`SelectSort`), and 1-tap quick-status card toggle (`ChangeTaskStatus`) in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListScreenTest.kt`

### Implementation for User Story 2

- [x] T014 [US2] Revamp `TaskListScreen.kt` (borderless `CircleShape` pill search on `surfaceContainerHigh`, edge-to-edge `LazyRow` unclipped filter chips, explicit sort-order header row with item count & `DropdownMenu` active checkmark, `LazyVerticalGrid` with `rememberLazyGridState()`, hidden scrollbars, and `onStatusToggle` wired to `TaskSummaryCard`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/list/TaskListScreen.kt`

---

## Phase 5: User Story 3 — Revamped Task Form with Soft Borderless Inputs, Quick Dates, Connected Groups & Sticky Save CTA (Priority: P1)

**Goal**: Deliver fast field task creation/editing with softly filled canvas inputs, deterministic 1-tap quick due-date chips (`Today`, `Tomorrow`, `Next week`, `Pick date`, `Clear`), connected Priority/Status segmented controls, and sticky keyboard-aware `Save task` bar (`FR-005`, `FR-006`, `FR-008`, `US3`).

**Independent Test**: `TaskFormViewModelTest` (`referenceDate` from `TimeProvider`) and `TaskFormScreenTest` covering soft borderless validation errors, quick due-date selection (`Today`, `Tomorrow`, `Next week`, `Clear`), connected Priority/Status selectors, sticky Save CTA, discard dialog, and dark/large-font layout.

### Tests for User Story 3 (Red First)

- [x] T015 [P] [US3] **Red/Test** (`FR-006`, `US3`): Add unit test verifying `TaskFormViewModel` populates `TaskFormUiState.referenceDate` deterministically from `TimeProvider` in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormViewModelTest.kt`
- [x] T016 [P] [US3] **Red/Test** (`FR-005`, `US3`): Add Compose UI tests verifying quick due-date chips (`Today`, `Tomorrow`, `Next week`, `Clear`), connected `Priority` and `Status` segmented controls, and always-visible sticky bottom `Save task` CTA (without needing scroll) across light, dark, and `2.0f` font scale in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormScreenTest.kt`

### Implementation for User Story 3

- [x] T017 [US3] Add `referenceDate` per `data-model.md` (`TaskFormUiState.referenceDate`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormContract.kt` and populate it via injected `TimeProvider` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormViewModel.kt`
- [x] T018 [US3] Revamp `TaskFormScreen.kt` (softly filled borderless `TextField`s on `surfaceContainerLow`, `FieldOpsSegmentedSelector` for `Priority` and `Status`, 1-tap quick due-date `FlowRow` with `Today`, `Tomorrow`, `Next week`, `Pick date`, `Clear`, and sticky keyboard-aware bottom `Surface` CTA) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/form/TaskFormScreen.kt`

---

## Phase 6: User Story 4 — Revamped Task Detail with Grouped Tonal Card & Connected Status Switcher (Priority: P2)

**Goal**: Deliver clean grouped tonal task metadata with overdue indicator, direct connected status switcher, and accessible Edit/Delete actions (`FR-004`, `FR-008`, `US4`).

**Independent Test**: `TaskDetailViewModelTest` (`isOverdue` mapping) and `TaskDetailScreenTest` covering overdue badge display, connected status switcher, Edit/Delete actions, NotFound, Error, action-error banner, and large-font dark theme.

### Tests for User Story 4 (Red First)

- [x] T019 [P] [US4] **Red/Test** (`FR-004`, `US4`): Add ViewModel tests verifying `TaskDetailUiModel.isOverdue` for past-due incomplete tasks vs. completed or future-due tasks in `app/src/test/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailViewModelTest.kt`
- [x] T020 [P] [US4] **Red/Test** (`FR-004`, `US4`): Add Compose UI tests verifying `OverdueBadge` rendering when `isOverdue = true`, connected status switcher interaction, and action error dismissal in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailScreenTest.kt`

### Implementation for User Story 4

- [x] T021 [US4] Add `isOverdue` per `data-model.md` (`TaskDetailUiModel.isOverdue`) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailContract.kt` and compute it via injected `TimeProvider` in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailViewModel.kt`
- [x] T022 [US4] Revamp `TaskDetailScreen.kt` (shadowless `FieldOpsSectionCard` with `OverdueBadge` + `TaskStatusBadge` + `TaskPriorityBadge`, clean metadata rows inside `surfaceContainerLow` schedule/info group, `FieldOpsSegmentedSelector` status switcher, rounded Edit & error-outlined Delete action row, inline tonal error banner, light/dark/large-font/expanded previews) in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/detail/TaskDetailScreen.kt`

---

## Phase 7: User Story 5 — Revamped Settings, Placeholder & Unavailable Screens (Priority: P2)

**Goal**: Align Settings, Account Placeholder, Sync Status Placeholder, and Unavailable Fallback screens with Feature `004` shadowless `FieldOpsSectionCard`, Cobalt-Blue tonal icon containers, and adaptive layouts (`FR-007`, `FR-008`, `US5`).

**Independent Test**: `SettingsScreenTest` and `PlaceholderScreensTest` across compact, expanded, dark, and `2.0f` font scale.

### Tests for User Story 5 (Red First)

- [x] T023 [P] [US5] **Red/Test** (`FR-007`, `US5`): Add Compose UI checks for grouped section cards and unavailable status badge rendering in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsScreenTest.kt` and `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/home/presentation/PlaceholderScreensTest.kt`

### Implementation for User Story 5

- [x] T024 [US5] Revamp `SettingsScreen.kt` using `FieldOpsSectionCard`, Cobalt-Blue tonal leading icon containers, refined dividers, and updated previews (including expanded & `1.5f` font scale) in `app/src/main/kotlin/com/harid/fieldopslite/feature/settings/presentation/SettingsScreen.kt`
- [x] T025 [US5] Revamp `PlaceholderComponents.kt` (`PlaceholderAdaptiveBody`, `UnavailableDestinationContent`) using `FieldOpsSectionCard`, tonal circular icon badges, rounded Cobalt-Blue CTAs, and `AccountPlaceholderScreen.kt` / `SyncStatusPlaceholderScreen.kt` if needed in `app/src/main/kotlin/com/harid/fieldopslite/feature/home/presentation/PlaceholderComponents.kt`

---

## Phase 8: Navigation E2E Alignment, Tracker Update & Full Verification (`FR-008`, `FR-009`)

**Purpose**: Ensure end-to-end Navigation 3 flow, quick-status card toggles, quick due-date creation, tracker update, and full Phase 4 reviews + CLI + emulator gates pass 100%.

- [x] T026 **Red/Green E2E** (`FR-001`–`FR-008`, `SC-003`): Update `MainNavigationTest.kt` for sticky `Save task` bar, quick due-date chip & connected selector usage, quick-status toggle verification, and explicit sort verification in `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt`
- [x] T027 (`FR-009`): Update `specs/README.md` on `feature/005-ui-screens-revamp` to mark Feature `005` as `In Review (PR Open)` with verified task and test counts once all gates pass
- [x] T028 Run full Phase 4 verification: Clean Architecture boundary audit, `adaptive`/`edge-to-edge`/`jetpack-compose-performance` audit, `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `android analyze` / `android preview`, and `connectedDebugAndroidTest` + live emulator walkthrough before single commit and PR creation

---

## Dependencies & Execution Order

- **Phase 1 & 2** -> block UI screen tasks in Phases 3–7.
- **US1 (Dashboard), US2 (Task List), US3 (Task Form), US4 (Task Detail), US5 (Settings & Placeholders)** are independent slices implemented sequentially in TDD order (`Red -> Green -> Refactor`).
- **Phase 8** runs after all story phases are complete and green.
