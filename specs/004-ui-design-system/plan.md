# Implementation Plan: Modern UI Design System & Navigation Shell

**Branch**: `feature/004-ui-design-system` | **Date**: 2026-12-20 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `specs/004-ui-design-system/spec.md`

## Summary

Upgrade FieldOps Lite's visual design system inside `:app` (`core/designsystem/`, `navigation/TopLevelNavigationShell.kt`, and shared `feature/task/presentation/components/TaskUiComponents.kt`) to a cohesive Material 3 Cobalt-Blue HCT tonal system with layered `surfaceContainer` roles, complete typography (`Typography`) and shape (`Shapes`) scales, `FieldOpsExtendedColors` semantic tokens for `To do`, `In progress`, `Completed`, and `Overdue`, surface-blended `FieldOpsTopAppBar` chrome replacing the flat `#C7E7FF` header slabs across existing screens, tonal `NavigationBar`/`NavigationRail` styling, and reworked shadowless `TaskSummaryCard` + `CenteredStatusMessage` + `FieldOpsSectionCard` shared primitives.

## Technical Context

**Language/Version**: Kotlin `2.3.20`, Java 17 toolchain (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`)
**Primary Dependencies**:
- Zero new dependencies added (`gradle/libs.versions.toml` unchanged):
  - Jetpack Compose BOM `2026.03.01` (`material3`, `ui`, `ui-tooling-preview`)
  - Jetpack Navigation 3 `1.2.2` (`navigation3-runtime`, `navigation3-ui`)
  - Vector drawable icons in `app/src/main/res/drawable/` (`ic_check`, `ic_play_arrow`, `ic_warning`, `ic_flag`, `ic_filter_list`, `ic_info` added locally as XML vectors)
**Storage**: None (pure UI/design-system feature; zero Room or DataStore changes).
**Testing**:
- Local unit tests (`app/src/test`, JUnit 5 `5.14.1`): `FieldOpsThemeTokensTest` verifying light/dark color contrast roles, `FieldOpsExtendedColors`, typography tabular numerals, and shape scale definitions.
- Instrumented / Compose UI tests (`app/src/androidTest`, JUnit 4 `createAndroidComposeRule`): `FieldOpsThemeAndChromeTest`, `TaskUiComponentsTest`, `TopLevelNavigationShellTest`, plus full Feature `001`–`003` regression suite (`MainNavigationTest`, `DashboardScreenTest`, `TaskListScreenTest`, `TaskDetailScreenTest`, `TaskFormScreenTest`, `SettingsScreenTest`, `PlaceholderScreensTest`).
**Target Platform**: Android API 28–37 (`:app` single-module Android application)
**Constraints**:
- `AGENTS.md` & Constitution strictly binding: pure Kotlin `domain` untouched (zero Android/Compose in `domain`), no new dependencies, no `NavController`, `>= 48dp` touch targets, `strings.xml` for all user-visible text, light/dark/large-font previews on every updated component/chrome file.
- `detekt` remains deferred until stable Kotlin 2.3 support exists (`AGENTS.md` §12).

## Constitution Check

| Principle / Gate | Compliance | Notes |
|---|---|---|
| **I. AGENTS.md Is Binding** | PASS | Single `:app`, Kotlin/Compose only, Navigation 3 preserved, KSP/Hilt untouched |
| **II. Test-First (NON-NEGOTIABLE)** | PASS | Every implementation task in `tasks.md` is preceded by a failing unit or Compose UI test task mapped to `FR-001`–`FR-008` |
| **III. Clean Architecture Boundaries** | PASS | All changes stay in `core/designsystem/`, `navigation/`, `res/`, and `presentation/components/` (plus top-bar usage updates in presentation screens); `domain` and `data` untouched |
| **IV. Spec-Driven Scope** | PASS | Strictly covers design tokens, navigation chrome, top bar migration, and shared task/status components; individual screen body redesigns belong to Feature `005` |
| **V. Verified Dependencies** | PASS | Zero dependencies added |
| **VI. Complete Features** | PASS | Light, dark, `2.0f` font scale, compact & expanded widths, accessible `>= 48dp` targets, colorblind-safe icon+label status/overdue pills |
| **VII. Simplicity** | PASS | Extends existing `core/designsystem/theme/` and `TaskUiComponents.kt` rather than introducing extra modules or custom canvas drawing |

## Project Structure

### Documentation (this feature)

```text
specs/004-ui-design-system/
├── spec.md         # Clarified specification
├── plan.md         # This file
├── data-model.md   # Color, Typography, Shape, ExtendedColors, and Shared Component contracts
└── tasks.md        # TDD task list
```

### Source Code Changes (`app/src/main/`)

```text
app/src/main/
├── res/
│   ├── drawable/
│   │   ├── ic_check.xml
│   │   ├── ic_play_arrow.xml
│   │   ├── ic_warning.xml
│   │   ├── ic_flag.xml
│   │   └── ic_filter_list.xml
│   └── values/strings.xml                                 # Accessible content descriptions for status toggle & status badges
└── kotlin/com/harid/fieldopslite/
    ├── core/designsystem/
    │   ├── theme/
    │   │   ├── Color.kt                                   # Full Light & Dark Cobalt-Blue M3 tonal schemes + FieldOpsExtendedColors
    │   │   ├── Shapes.kt                                  # M3 Shapes scale (extraSmall..extraLarge)
    │   │   ├── Type.kt                                    # Full M3 Typography scale with tabular numerals on numeric styles
    │   │   ├── Dimens.kt                                  # Refined spacing, corner, status icon & stroke tokens
    │   │   └── Theme.kt                                   # FieldOpsLiteTheme providing colorScheme, shapes, typography, LocalFieldOpsColors
    │   └── component/
    │       └── FieldOpsChrome.kt                          # Surface-blended FieldOpsTopAppBar + FieldOpsSectionCard + previews
    ├── navigation/
    │   └── TopLevelNavigationShell.kt                     # Tonal NavigationBar & NavigationRail styling + previews
    ├── feature/home/presentation/
    │   └── PlaceholderComponents.kt                       # Adopt FieldOpsTopAppBar + tonal surface styling
    ├── feature/settings/presentation/
    │   └── SettingsScreen.kt                              # Adopt FieldOpsTopAppBar
    └── feature/task/presentation/
        ├── components/TaskUiComponents.kt                 # Reworked TaskSummaryCard (leading status toggle + single-line metadata), TaskStatusBadge, OverdueBadge, CenteredStatusMessage + previews
        ├── dashboard/DashboardScreen.kt                   # Adopt FieldOpsTopAppBar
        ├── list/TaskListScreen.kt                         # Adopt FieldOpsTopAppBar
        ├── detail/TaskDetailScreen.kt                     # Adopt FieldOpsTopAppBar
        └── form/TaskFormScreen.kt                         # Adopt FieldOpsTopAppBar
```

## Complexity Tracking

No Constitution or `AGENTS.md` violations; no complexity exceptions required.
