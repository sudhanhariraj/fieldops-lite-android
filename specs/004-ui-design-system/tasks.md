---
description: "TDD task list for Feature 004: Modern UI Design System & Navigation Shell"
---

# Tasks: Modern UI Design System & Navigation Shell

**Input**: Design documents from `specs/004-ui-design-system/`
**Prerequisites**: `spec.md` (clarified), `plan.md`, `data-model.md`

**Tests**: Mandatory TDD per `AGENTS.md` §11 and Constitution Principle II (Red → Green → Refactor). Every implementation task is preceded by its failing test task tagged with requirement/story IDs (`FR-xxx`, `USx`, `SC-xxx`).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`, `[US2]`, `[US3]`)
- Exact file paths included in every task

---

## Phase 1: Setup (Icons & Strings)

**Purpose**: Add local Material 3 status/indicator vector drawables and localized accessibility descriptions required by shared badges and task cards (`FR-004`, `FR-005`, `FR-007`).

- [x] T001 [P] Add vector drawables `ic_check.xml`, `ic_play_arrow.xml`, `ic_warning.xml`, `ic_flag.xml`, and `ic_filter_list.xml` in `app/src/main/res/drawable/` (`FR-004`, `FR-005`)
- [x] T002 [P] Add accessibility content description strings (`cd_status_toggle_todo`, `cd_status_toggle_in_progress`, `cd_status_toggle_completed`, `badge_offline_ready`) in `app/src/main/res/values/strings.xml` (`FR-004`, `FR-007`)

---

## Phase 2: User Story 1 - Modern Cobalt-Blue Theme, Typography & Shapes (Priority: P1)

**Goal**: Deliver the full Cobalt-Blue HCT light/dark `ColorScheme` with `surfaceContainer*` roles, `FieldOpsExtendedColors` semantic status/overdue tokens (`LocalFieldOpsColors`), `FieldOpsTypography` with tabular numerals, `FieldOpsShapes`, and updated `FieldOpsDimens` (`FR-001`, `FR-002`, `FR-008`, `SC-001`).

**Independent Test**: Verify light/dark palette distinctness, semantic token contrast pairings, tabular numeral configuration, shape corner radii, and default static palette (`dynamicColor = false`) in JUnit 5 and Compose UI theme tests.

### Tests (Write First — Must Fail Before Implementation)

- [x] T003 [P] [US1] Write JUnit 5 unit tests in `app/src/test/kotlin/com/harid/fieldopslite/core/designsystem/theme/FieldOpsThemeTokensTest.kt` verifying `LightColorScheme` and `DarkColorScheme` Cobalt-Blue primary (`0xFF1D5BD6` / `0xFFA8C7FA`), layered `surfaceContainerLowest..Highest` hierarchy, `FieldOpsExtendedColors` (`todoContainer`, `inProgressContainer`, `completedContainer`, `overdueContainer` and `on*` pairs), `FieldOpsTypography` `tnum` feature on `displaySmall`/`headlineMedium`, and `FieldOpsShapes` (`FR-001`, `FR-002`, `FR-008`, `US1`, `SC-001`)
- [x] T004 [P] [US1] Write Compose UI theme propagation tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/core/designsystem/theme/FieldOpsThemeTest.kt` verifying `FieldOpsTheme.colors` (`LocalFieldOpsColors`) light vs. dark values, `MaterialTheme.shapes`, and default `dynamicColor = false` Cobalt-Blue primary color (`FR-001`, `FR-002`, `FR-008`, `US1`, `SC-001`)

### Implementation

- [x] T005 [P] [US1] Implement full Light & Dark Cobalt-Blue `ColorScheme` constants and `FieldOpsExtendedColors` (`FieldOpsExtendedColors.todoContainer`, `.onTodoContainer`, `.inProgressContainer`, `.onInProgressContainer`, `.completedContainer`, `.onCompletedContainer`, `.overdueContainer`, `.onOverdueContainer`) in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Color.kt` (depends on T003) (`FR-001`, `US1`)
- [x] T006 [P] [US1] Implement `FieldOpsShapes` (`extraSmall`, `small`, `medium`, `large`, `extraLarge`), full `FieldOpsTypography` scale with `fontFeatureSettings = "tnum"` on numeric display/headline styles, and updated `FieldOpsDimens` in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Shapes.kt`, `Type.kt`, and `Dimens.kt` (depends on T003) (`FR-002`, `US1`)
- [x] T007 [US1] Update `FieldOpsLiteTheme` and add `FieldOpsTheme` accessor (`LocalFieldOpsColors`) in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Theme.kt` (depends on T004, T005, T006) (`FR-001`, `FR-002`, `FR-008`, `US1`)

**Checkpoint**: Theme tokens, semantic colors, typography, and shapes pass unit and Compose UI tests in both light and dark themes.

---

## Phase 3: User Story 2 - Shared Status Badges, Task Cards & Empty/Error States (Priority: P1)

**Goal**: Rework `TaskSummaryCard`, `TaskStatusBadge`, `TaskPriorityBadge`, `OverdueBadge`, and `CenteredStatusMessage`, and introduce `FieldOpsSectionCard` so `To do`, `In progress`, `Completed`, and `Overdue` indicators are unmistakable, colorblind-safe, and accessible (`FR-004`, `FR-005`, `FR-007`, `SC-002`, `SC-005`).

**Independent Test**: Render `TaskSummaryCard` across `TODO`, `IN_PROGRESS`, `COMPLETED`, overdue, and non-overdue states plus `CenteredStatusMessage` in light, dark, and `2.0f` font scale, verifying distinct status/overdue indicators, quick-status toggle callback, card click callback, and `>= 48dp` touch targets.

### Tests (Write First — Must Fail Before Implementation)

- [x] T008 [US2] Write Compose UI tests in `app/src/androidTest/kotlin/com/harid/fieldopslite/feature/task/presentation/components/TaskUiComponentsTest.kt` verifying: (a) `TaskSummaryCard` renders distinct `To do`, `In progress`, `Completed`, and `Overdue` badges with accessible labels; (b) tapping the leading quick-status toggle triggers `onStatusToggle` without triggering card click, while tapping card title triggers `onClick`; (c) quick-status toggle touch target is `>= 48dp`; (d) `CenteredStatusMessage` displays icon, title, message, and recovery button; and (e) dark theme + `2.0f` font scale remain legible without clipping (`FR-004`, `FR-005`, `FR-007`, `US2`, `SC-002`, `SC-005`)

### Implementation

- [x] T009 [US2] Add `FieldOpsSectionCard` in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChrome.kt` and rework `TaskStatusBadge`, `TaskPriorityBadge`, `OverdueBadge`, `TaskSummaryCard` (shadowless `surfaceContainerLowest` surface, leading `>= 48dp` status circle toggle `○`/`▶`/`✓`, single-line metadata with `FieldOpsTheme.colors` status/overdue pills), and `CenteredStatusMessage` (with optional `iconResId` badge) + light/dark/large-font previews in `app/src/main/kotlin/com/harid/fieldopslite/feature/task/presentation/components/TaskUiComponents.kt` (depends on T001, T002, T007, T008) (`FR-004`, `FR-005`, `FR-007`, `US2`)

**Checkpoint**: Shared task card, status/overdue pills, and status states pass all UI and accessibility tests.

---

## Phase 4: User Story 3 - Surface-Blended Top Bars & Modern Adaptive Navigation Shell (Priority: P2)

**Goal**: Provide `FieldOpsTopAppBar` replacing the flat `#C7E7FF` header slabs across existing screens and modernize `TopLevelNavigationShell` (`NavigationBar` and `NavigationRail`) with tonal surface styling and active pill indicators (`FR-003`, `FR-006`, `FR-007`, `SC-003`, `SC-005`).

**Independent Test**: Test `FieldOpsTopAppBar` title/back/action rendering and `TopLevelNavigationShell` compact (`< 600dp`), expanded (`>= 600dp`), and hidden-chrome states in light/dark/large-font modes, then verify all existing screens adopt `FieldOpsTopAppBar`.

### Tests (Write First — Must Fail Before Implementation)

- [x] T010 [P] [US3] Write Compose UI tests for `FieldOpsTopAppBar` and `FieldOpsSectionCard` in `app/src/androidTest/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChromeTest.kt` verifying title, optional back navigation (`>= 48dp` target), optional trailing badge, and dark/large-font legibility (`FR-003`, `FR-005`, `FR-007`, `US3`, `SC-005`)
- [x] T011 [P] [US3] Extend `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/TopLevelNavigationShellTest.kt` to verify active selected-state semantics and dark-mode / large-font legibility for `NavigationBar` (`< 600dp`) and `NavigationRail` (`>= 600dp`) alongside `showTopLevelNavigation = false` (`FR-006`, `FR-007`, `US3`, `SC-003`)

### Implementation

- [x] T012 [US3] Implement surface-blended `FieldOpsTopAppBar` (with light/dark previews) in `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChrome.kt` and update `TopLevelNavigationShell` tonal `NavigationBar`/`NavigationRail` colors (`surfaceContainerLow` + `primaryContainer` active pill indicator) + previews in `app/src/main/kotlin/com/harid/fieldopslite/navigation/TopLevelNavigationShell.kt` (depends on T007, T010, T011) (`FR-003`, `FR-006`, `FR-007`, `US3`)
- [x] T013 [US3] Adopt `FieldOpsTopAppBar` across `PlaceholderComponents.kt`, `DashboardScreen.kt`, `TaskListScreen.kt`, `TaskDetailScreen.kt`, `TaskFormScreen.kt`, and `SettingsScreen.kt` (replacing flat `primaryContainer` top-bar slabs) (depends on T012) (`FR-003`, `US3`)

**Checkpoint**: All screens render surface-blended top bars and modern tonal navigation chrome with zero regressions.

---

## Phase 5: Polish, Reviews & Full Quality Gates

**Purpose**: Verify Clean Architecture boundaries, `/speckit-analyze`, Android skill reviews, `android` CLI checks, emulator end-to-end verification, and `specs/README.md` tracker update (`FR-007`, `SC-004`, `SC-005`).

- [x] T014 Run Clean Architecture boundary check, `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug spotlessCheck connectedDebugAndroidTest`, `android studio analyze-file`, `android analyze`, `android preview list/render`, and live emulator verification on `Medium_Phone_API_37.0`, then mark Feature `004` complete and update `specs/README.md` (`SC-001`–`SC-005`)

---

## Dependencies & Execution Order

- **Phase 1 (Setup)** → **Phase 2 (`US1`: Theme/Colors/Type/Shapes)** → **Phase 3 (`US2`: Shared Task Cards & Badges)** & **Phase 4 (`US3`: TopAppBar & Nav Shell)** → **Phase 5 (Gates & Emulator Verification)**.
- Every test task (`T003`, `T004`, `T008`, `T010`, `T011`) MUST be written and observed failing before its paired implementation task (`T005`–`T007`, `T009`, `T012`).
