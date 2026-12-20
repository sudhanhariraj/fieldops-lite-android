# Quickstart Validation Guide: Feature 005

## 1. Local Build, Unit Tests, Lint & Format Gates

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
```

## 2. Connected Instrumented UI & Navigation Tests

Ensure an emulator/device is booted (`adb devices`) with animations ready and clean initial app state (`adb shell pm clear com.harid.fieldopslite`), then run:

```powershell
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat installDebug
```

## 3. End-to-End Visual Walkthrough Checklist (Emulator)

1. Launch `com.harid.fieldopslite/.MainActivity`.
2. **Empty Dashboard -> Create Task (Form Revamp)**: Verify softly filled borderless inputs, tap quick date chips (`Today` / `Tomorrow` / `Next week` / `Pick date` + `Clear`), connected `Priority` and `Status` segmented controls, and sticky `Save task` bar with keyboard open & closed.
3. **Dashboard Revamp**: Verify concise header + `Offline ready` pill, 2x2 tonal KPI cards (`Total`, `To do`, `In progress`, `Completed`) with tabular counts, overdue strip visibility when overdue task exists (and tapping it navigates to Tasks), and 1-tap quick-status circle toggle on an upcoming task card.
4. **Task List Revamp**: Verify embedded pill search bar + clear icon, unclipped horizontal filter chips, explicit visible sort order bar with checkmark in sort menu, hidden scrollbars, and 1-tap quick-status card toggle.
5. **Task Detail Revamp**: Tap a task card; verify grouped tonal `FieldOpsSectionCard`, overdue/status/priority pills, connected status switcher, Edit flow, and Delete confirmation.
6. **Settings & Placeholders Revamp**: Verify grouped `FieldOpsSectionCard` sections with Cobalt-Blue tonal icons, `Account` placeholder, `Sync Status` placeholder, back navigation, dark mode, and landscape/expanded layout.
