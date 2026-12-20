# Implementation Plan: Modern UI Revamp for Core Screens

**Branch**: `feature/005-ui-screens-revamp` | **Date**: 2026-12-20 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/005-ui-screens-revamp/spec.md](spec.md)

## Summary

Revamp all core screens (`DashboardScreen`, `TaskListScreen`, `TaskDetailScreen`, `TaskFormScreen`, `SettingsScreen`, `AccountPlaceholderScreen`, `SyncStatusPlaceholderScreen`, `UnavailableDestinationScreen`) using Feature `004`'s Cobalt-Blue Material 3 design system (`FieldOpsTheme`, `FieldOpsTopAppBar`, `FieldOpsSectionCard`, `TaskSummaryCard`, `CenteredStatusMessage`) plus clean connected segmented button groups, tonal borderless form inputs, 1-tap quick due-date chips, explicit sort-order controls, unclipped filters, Dashboard overdue strip & quick-status toggles, while preserving 100% of Feature `001`–`004` functionality and Clean Architecture boundaries.

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**: Jetpack Compose Material 3 (`Compose BOM 2026.03.01`), Navigation 3 (`1.2.2`), Hilt (`2.61` with KSP), Room (`2.8.5`), Coroutines/Flow (`1.11.0`) — zero new external dependencies added
**Storage**: Existing local Room database (zero schema changes)
**Testing**: JUnit 5 + `kotlinx-coroutines-test` + Turbine (unit tests); JUnit 4 + `createAndroidComposeRule` (UI & navigation instrumented tests)
**Target Platform**: Android (`minSdk 28`, `compileSdk 37`, `targetSdk 37`)
**Project Type**: Single `:app` Android module packaged by feature
**Performance Goals**: Strong Skipping compliance, `LazyRow`/`LazyVerticalGrid` primitive keys + `contentType`, saveable scroll states (`rememberLazyListState()`, `rememberLazyGridState()`, `rememberScrollState()`), zero I/O or clock reads in composition
**Constraints**: Pure Kotlin `domain`, ViewModels call use cases only, `>= 48dp` touch targets, `2.0f` font-scale legibility, light/dark/large-font/expanded previews, `spotlessCheck` + `lintDebug` clean

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Complies fully — MVVM + Clean Architecture, Navigation 3 only, Kotlin/Compose only, verified BOM versions, zero deprecated APIs.
- **II. Test-First**: Enforced — every domain, ViewModel, component, screen UI, and navigation change starts with a failing Red test before implementation.
- **III. Clean Architecture Boundaries**: `DashboardSummary` (`domain`) stays pure Kotlin; `DashboardViewModel`, `TaskDetailViewModel`, `TaskFormViewModel` call use cases and `TimeProvider` only; no repository or data access from composables.
- **IV. Spec-Driven Scope**: Strictly implements `FR-001`–`FR-009` and `US1`–`US5`.
- **V. Verified Dependencies**: Zero dependency additions or version changes (`libs.versions.toml` untouched).
- **VI. Complete Features**: Covers Loading, Empty, No Results, Content (overdue & non-overdue), Error, NotFound, dark/light themes, `1.5f`–`2.0f` font scale, compact & expanded (`>= 600dp`) widths.
- **VII. Simplicity**: Reuses Material 3 `SingleChoiceSegmentedButtonRow` / `TextField` / Feature `004` `FieldOpsSectionCard` and extracts one shared `FieldOpsSegmentedSelector` helper instead of duplicating segmented selector styling across Detail and Form.

## Project Structure

### Documentation (this feature)

```text
specs/005-ui-screens-revamp/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── checklists/
│   └── requirements.md
└── tasks.md
```

### Source Code & Tests Affected

- **Domain**:
  - `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/model/DashboardSummary.kt` (`overdueCount`)
  - `app/src/main/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCase.kt`
  - `app/src/test/kotlin/com/harid/fieldopslite/feature/task/domain/usecase/ObserveDashboardSummaryUseCaseTest.kt`
- **Design System & Resources**:
  - `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/theme/Dimens.kt`
  - `app/src/main/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChrome.kt` (`FieldOpsSegmentedSelector`)
  - `app/src/main/res/drawable/` (`ic_palette.xml`, `ic_person.xml`, `ic_sync.xml`, `ic_info.xml`, `ic_schedule.xml`)
  - `app/src/main/res/values/strings.xml`
  - `app/src/androidTest/kotlin/com/harid/fieldopslite/core/designsystem/component/FieldOpsChromeTest.kt`
- **Presentation Mappers & Screen ViewModels/Screens**:
  - `feature/task/presentation/mapper/TaskUiMappers.kt` (`nextQuickStatus()`) + `TaskUiMappersTest.kt`
  - `feature/task/presentation/dashboard/{DashboardContract, DashboardViewModel, DashboardScreen}.kt` + `DashboardViewModelTest.kt` + `DashboardScreenTest.kt`
  - `feature/task/presentation/list/TaskListScreen.kt` + `TaskListScreenTest.kt`
  - `feature/task/presentation/detail/{TaskDetailContract, TaskDetailViewModel, TaskDetailScreen}.kt` + `TaskDetailViewModelTest.kt` + `TaskDetailScreenTest.kt`
  - `feature/task/presentation/form/{TaskFormContract, TaskFormViewModel, TaskFormScreen}.kt` + `TaskFormViewModelTest.kt` + `TaskFormScreenTest.kt`
  - `feature/settings/presentation/SettingsScreen.kt` + `SettingsScreenTest.kt`
  - `feature/home/presentation/{PlaceholderComponents, AccountPlaceholderScreen, SyncStatusPlaceholderScreen}.kt` + `PlaceholderScreensTest.kt`
  - `app/src/androidTest/kotlin/com/harid/fieldopslite/navigation/MainNavigationTest.kt`
- **Backlog Tracker**:
  - `specs/README.md` (mark Feature `005` status ahead of PR review)

## Complexity Tracking

No Constitution or `AGENTS.md` exceptions required.
