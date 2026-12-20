# Feature Specification: Modern UI Design System & Navigation Shell

**Feature Branch**: `feature/004-ui-design-system`
**Created**: 2026-12-20
**Status**: Clarified
**Input**: Upgrade FieldOps Lite's visual foundation to a modern, accessible Material 3 design system (Cobalt-Blue tonal palette, complete typography and shape scales, surface-blended navigation chrome, and reworked shared task/status/empty-state components) based on the user-approved visual design so Features `005`–`010` build on a cohesive modern UI.

## Clarifications

### Session 2026-12-20

- Q: How should the visual revamp be sequenced relative to `004`–`008`? → A: Place the UI revamp ahead of Authentication/Sync as **Feature `004` (Design System & Navigation Shell)** and **Feature `005` (Core Screens UI Revamp)**, shifting the remaining unstarted draft specs to `006`–`010`.
- Q: Which color palette and dynamic-color behavior should be used? → A: Use the approved **Cobalt-Blue HCT tonal color system** (calm `#F6F8FC` light / `#0F141A` dark canvas, shadowless `#FFFFFF` / `#182029` tonal cards, `#1D5BD6` / `#A8C7FA` primary, reserving `error`/`errorContainer` strictly for `Overdue` and destructive actions) as the default brand experience, keeping dynamic color as an optional theme flag (`dynamicColor = false` by default).
- Q: How should task status and overdue urgency be indicated on shared task cards? → A: Pair a leading 1-tap circular status indicator (`○` To do, sky-blue `▶` In progress, emerald `✓` Completed) with distinct, colorblind-safe tonal status/overdue pills (`▲ Overdue` in coral error container, `In progress` in sky-blue container, `✓ Completed` in emerald container) and clean single-line metadata without side accent stripes or cluttered multi-box badges.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Experience a cohesive modern theme in light and dark mode (Priority: P1)

As a field worker, I see a calm, modern, legible color and surface hierarchy across light and dark modes where cards, inputs, headers, and urgent warnings are visually distinct without harsh borders or flat colored header slabs.

**Why this priority**: Color, surface depth, typography, and shapes define the visual foundation inherited by every screen in Features `005`–`010`.

**Independent Test**: Render themed surfaces, typography styles, shapes, and semantic status palettes in light and dark themes and verify exact role pairings, contrast separation, and tabular numeric styling.

**Acceptance Scenarios**:

1. **Given** the light or dark theme is active, **When** screens and containers render, **Then** layered tonal surface roles distinguish canvas, cards, low containers, and high containers without relying on heavy outlines.
2. **Given** a device setting switches between light and dark mode, **When** the app renders, **Then** primary, surface, container, and semantic status/overdue roles update consistently with readable foreground pairings.

---

### User Story 2 - Scan task status and overdue urgency effortlessly (Priority: P1)

As a field worker, I can tell at a single glance whether a task is `To do`, `In progress`, `Completed`, or `Overdue` using clear icons and tonal pills, and tap the leading status indicator directly from a task card.

**Why this priority**: Users flagged the original status/overdue badges as unclear; clear shared components ensure Dashboard, Task List, and future screens speak one consistent visual language.

**Independent Test**: Render the shared task summary card, status/overdue pills, and empty/error state components across all task statuses, overdue states, dark theme, and `2.0f` font scale, verifying icon/label clarity, click callbacks, and touch targets.

**Acceptance Scenarios**:

1. **Given** tasks in `To do`, `In progress`, `Completed`, and overdue states, **When** shared task cards render, **Then** each state shows a distinct leading icon indicator and tonal pill label without color-only ambiguity.
2. **Given** a user taps a task card's quick-status indicator or card body, **When** the interaction occurs, **Then** both actions invoke their distinct callbacks and meet minimum `48dp` touch target guidance.
3. **Given** an empty, loading, or error state occurs, **When** the shared status view renders, **Then** it displays an icon badge, clear title/supporting message, and an accessible recovery or creation action.

---

### User Story 3 - Navigate with clean adaptive chrome (Priority: P2)

As a user on phone or tablet/landscape widths, I can switch between Dashboard, Tasks, and Settings through modern tonal navigation chrome and surface-blended headers without losing back-stack state or touch ergonomics.

**Why this priority**: Modernizing the navigation shell and top bar styling removes the dated flat header look across every top-level destination at once.

**Independent Test**: Render the adaptive navigation shell at compact (`< 600dp`) and expanded (`>= 600dp`) widths and on secondary routes, verifying `NavigationBar` vs. `NavigationRail` visibility, active pill styling, and destination switching.

**Acceptance Scenarios**:

1. **Given** a compact viewport (`< 600dp`), **When** a top-level destination is active, **Then** a tonal bottom `NavigationBar` displays `Dashboard`, `Tasks`, and `Settings` with active pill styling.
2. **Given** an expanded viewport (`>= 600dp`), **When** a top-level destination is active, **Then** a tonal `NavigationRail` is shown on the leading edge while bottom navigation is hidden.
3. **Given** a secondary route is active, **When** the shell renders, **Then** top-level navigation chrome is hidden.

---

### Edge Cases

- Enlarged system font scaling (`2.0f`) on task card metadata pills, status labels, and navigation bar labels without clipping or overlapping.
- Long task titles and descriptions on narrow phones (`320dp`–`360dp` width) alongside the leading status button.
- Color-blind accessibility: status and overdue indicators always combine text + distinct shape/icon with tonal color.
- Preserving existing Feature `001`–`003` screens and tests cleanly while upgrading shared theme, shell, and shared components prior to Feature `005`'s screen-level layout overhaul.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The design system MUST define complete light and dark color schemes with layered tonal surface roles (`surface`, `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `outline`, `outlineVariant`) and the approved Cobalt-Blue brand palette (`#1D5BD6` light / `#A8C7FA` dark primary) plus dedicated semantic status/overdue color pairs (`To do`, `In progress`, `Completed`, `Overdue`) provided through the theme.
- **FR-002**: The design system MUST define a complete typography scale (display, headline, title, body, label) with tabular numeric styling for workload counts, and a cohesive shape scale (`extraSmall` through `extraLarge`) plus shared spacing/elevation tokens.
- **FR-003**: The design system MUST provide modern surface-blended top app bar chrome defaults/components (replacing flat high-contrast colored header slabs) while preserving edge-to-edge inset handling and scroll-under contrast.
- **FR-004**: Shared task card components MUST use shadowless tonal surfaces (`surfaceContainerLowest` on `surface`), a leading `>= 48dp` touch-target quick-status toggle indicator (`To do` circle, `In progress` active play badge, `Completed` checkmark circle), concise title/subtitle hierarchy, and clean single-line metadata featuring unmistakable tonal pills for `In progress`, `Completed`, and `Overdue` (`errorContainer` + warning icon).
- **FR-005**: Shared UI primitives MUST provide reworked `TaskStatusBadge`, `TaskPriorityBadge`, `OverdueBadge`, grouped tonal section containers (`FieldOpsSectionCard`), and expressive centered loading/empty/error views (`CenteredStatusMessage`) with tonal icon containers.
- **FR-006**: The adaptive `TopLevelNavigationShell` MUST render modern tonal `NavigationBar` (`< 600dp`) and `NavigationRail` (`>= 600dp`) styling with clear active pill indicators, preserving multi-stack navigation and hiding top-level chrome on secondary routes.
- **FR-007**: All updated design tokens, navigation chrome, and shared components MUST maintain `>= 48dp` touch targets, `contentDescription`s for non-decorative icons, `2.0f` font-scale legibility, light/dark previews, and pure-Kotlin Clean Architecture boundaries (zero business logic in design components).
- **FR-008**: The theme MUST default to the static Cobalt-Blue brand palette (`dynamicColor = false`) while preserving optional `dynamicColor = true` support on Android 12+.

### Key Entities *(include if feature involves data)*

- **Semantic Status Palette (`FieldOpsExtendedColors`)**: Theme-scoped light/dark container and content color tokens for `To do`, `In progress`, `Completed`, and `Overdue` states.
- **Shared UI Components**: Theme-styled top bar, `FieldOpsSectionCard`, `TaskSummaryCard` (with optional quick-status click callback), status/overdue pills, and centered status views.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Automated unit and UI tests verify all light/dark theme color roles, `FieldOpsExtendedColors` semantic tokens, typography styles, and shape tokens.
- **SC-002**: Automated Compose UI tests verify the reworked `TaskSummaryCard`, status/overdue pills (`To do`, `In progress`, `Completed`, `Overdue`), quick-status toggle callback, and `CenteredStatusMessage` across light, dark, and `2.0f` font scale.
- **SC-003**: Automated Compose UI tests verify `TopLevelNavigationShell` compact (`< 600dp`), expanded (`>= 600dp`), and hidden-chrome secondary states.
- **SC-004**: Full Gradle and emulator verification (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`) passes 100% with zero regressions to Features `001`–`003`.
- **SC-005**: Light, dark, large-font, and expanded Compose previews render cleanly via `android preview` and live on the emulator.

## Assumptions

- Feature `004` upgrades `core/designsystem/`, `navigation/TopLevelNavigationShell.kt`, and shared `TaskUiComponents.kt` (plus top bar styling / quick-status callback hook compatibility for existing screens) while preserving existing screen layouts until Feature `005` revamps each individual screen (`DashboardScreen`, `TaskListScreen`, `TaskDetailScreen`, `TaskFormScreen`, `SettingsScreen`, and placeholders) in depth.
- All user-visible strings and vector icons (`ic_play_arrow` / `ic_check` / `ic_warning` / `ic_flag`, etc.) use local vector drawables and `strings.xml` without adding external dependencies (`AGENTS.md` §4).
