# Quickstart Validation Guide: Task Management Experience

**Feature**: `003-task-management-ui` | **Date**: 2026-12-18

## Prerequisites

- Feature 001 foundation and Feature 002 domain/Room persistence present on `feature/003-task-management-ui`.
- Android SDK 37 configured (`minSdk = 28`, `targetSdk = 37`), JDK 17/21 available for Gradle.
- Android Emulator / connected device for instrumented UI + end-to-end verification.

## Verification Commands

1. **Local Unit Tests (Domain, ViewModels, Navigation Controller)**:
   ```powershell
   ./gradlew.bat testDebugUnitTest
   ```
   Verifies `ObserveDashboardSummaryUseCase`, `GetActiveOwnerScopeUseCase`, `GetAppInfoUseCase`, `DashboardViewModel`, `TaskListViewModel`, `TaskDetailViewModel`, `TaskFormViewModel`, `SettingsViewModel`, and `AppNavigator`.

2. **Build, Lint & Formatting Gates**:
   ```powershell
   ./gradlew.bat assembleDebug lintDebug spotlessCheck
   ```

3. **Instrumented Compose UI & Navigation Tests**:
   ```powershell
   ./gradlew.bat connectedDebugAndroidTest
   ```
   Verifies:
   - Compact (`NavigationBar`) vs. expanded (`NavigationRail`) top-level navigation across Dashboard, Tasks, and Settings.
   - Dashboard counts, upcoming due-dated incomplete tasks (max 5, overdue badge, excludes completed/undated), and empty state.
   - Full create -> inspect -> edit -> status change -> delete confirmation -> list/dashboard update flow against real Room persistence (`SC-001`, `SC-002`).
   - Validation feedback (`BlankTitle`, `TitleTooLong`, `DescriptionTooLong`) and unsaved-changes "Discard changes?" dialog (`FR-006`).
   - Search, status/priority filter, sort order, no-results state, and clear criteria (`FR-004`, `SC-003`).
   - Settings read-only `"Follows system theme"`, app info, and Account / Sync Status placeholder navigation (`FR-009`).
   - Dark theme, large font scale (`fontScale >= 1.5f` / `2.0f`), and accessibility semantics (`FR-011`, `SC-005`).

4. **Interactive Emulator Walkthrough**:
   Install debug APK (`./gradlew.bat installDebug`), launch `com.harid.fieldopslite/.MainActivity`, verify light/dark modes, landscape/tablet width switching (`NavigationBar` <-> `NavigationRail`), create/edit/delete/filter journeys, and inspect layout & screenshots via `android layout` and `android screen capture`.
