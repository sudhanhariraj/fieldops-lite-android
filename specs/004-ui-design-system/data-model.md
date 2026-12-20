# Design System Tokens & Component Contracts: Feature 004

**Feature**: `004-ui-design-system` | **Date**: 2026-12-20

---

## 1. Color & Semantic Token Model (`core/designsystem/theme/Color.kt` & `Theme.kt`)

### Brand & Tonal Surface Roles (Light & Dark)
- **Light Scheme (`LightColorScheme`)**:
  - `primary = Color(0xFF1D5BD6)`, `onPrimary = Color(0xFFFFFFFF)`
  - `primaryContainer = Color(0xFFD8E2FF)`, `onPrimaryContainer = Color(0xFF001A41)`
  - `secondary = Color(0xFF535E71)`, `onSecondary = Color(0xFFFFFFFF)`
  - `secondaryContainer = Color(0xFFD7E2F9)`, `onSecondaryContainer = Color(0xFF101B2C)`
  - `tertiary = Color(0xFF0F6D4D)`, `onTertiary = Color(0xFFFFFFFF)`
  - `tertiaryContainer = Color(0xFFD1FAE5)`, `onTertiaryContainer = Color(0xFF064E3B)`
  - `background = Color(0xFFF6F8FC)`, `onBackground = Color(0xFF111827)`
  - `surface = Color(0xFFF6F8FC)`, `onSurface = Color(0xFF111827)`
  - `surfaceVariant = Color(0xFFE1E7F0)`, `onSurfaceVariant = Color(0xFF475569)`
  - `surfaceContainerLowest = Color(0xFFFFFFFF)`
  - `surfaceContainerLow = Color(0xFFF0F4FA)`
  - `surfaceContainer = Color(0xFFEBF0F8)`
  - `surfaceContainerHigh = Color(0xFFE4EBF5)`
  - `surfaceContainerHighest = Color(0xFFDDE5F0)`
  - `outline = Color(0xFF747E8F)`, `outlineVariant = Color(0xFFD5DEE9)`
  - `error = Color(0xFFBA1A1A)`, `onError = Color(0xFFFFFFFF)`
  - `errorContainer = Color(0xFFFFDAD6)`, `onErrorContainer = Color(0xFF410002)`

- **Dark Scheme (`DarkColorScheme`)**:
  - `primary = Color(0xFFA8C7FA)`, `onPrimary = Color(0xFF062E6F)`
  - `primaryContainer = Color(0xFF1E4287)`, `onPrimaryContainer = Color(0xFFD8E2FF)`
  - `secondary = Color(0xFFBCC7DC)`, `onSecondary = Color(0xFF263141)`
  - `secondaryContainer = Color(0xFF3C4758)`, `onSecondaryContainer = Color(0xFFD7E2F9)`
  - `tertiary = Color(0xFF7CE2B7)`, `onTertiary = Color(0xFF003825)`
  - `tertiaryContainer = Color(0xFF0E4431)`, `onTertiaryContainer = Color(0xFFD1FAE5)`
  - `background = Color(0xFF0F141A)`, `onBackground = Color(0xFFE6ECF4)`
  - `surface = Color(0xFF0F141A)`, `onSurface = Color(0xFFE6ECF4)`
  - `surfaceVariant = Color(0xFF26313E)`, `onSurfaceVariant = Color(0xFF9AA8BA)`
  - `surfaceContainerLowest = Color(0xFF161D26)`
  - `surfaceContainerLow = Color(0xFF182029)`
  - `surfaceContainer = Color(0xFF1D2631)`
  - `surfaceContainerHigh = Color(0xFF25303E)`
  - `surfaceContainerHighest = Color(0xFF2F3B4B)`
  - `outline = Color(0xFF8C98A8)`, `outlineVariant = Color(0xFF2C3746)`
  - `error = Color(0xFFFFB4AB)`, `onError = Color(0xFF690005)`
  - `errorContainer = Color(0xFF7D1D1D)`, `onErrorContainer = Color(0xFFFFDAD6)`

### `FieldOpsExtendedColors` (provided via `LocalFieldOpsColors` & `FieldOpsTheme.colors`)

| Field | Purpose | Light / Dark Source |
|---|---|---|
| `FieldOpsExtendedColors.todoContainer` | `To do` pill & status badge background | `0xFFE8EEF6` / `0xFF25303D` |
| `FieldOpsExtendedColors.onTodoContainer` | `To do` pill & status icon foreground | `0xFF334155` / `0xFFCBD5E1` |
| `FieldOpsExtendedColors.inProgressContainer` | `In progress` pill & active circle container | `0xFFD8E2FF` / `0xFF1E4287` |
| `FieldOpsExtendedColors.onInProgressContainer` | `In progress` pill & play icon foreground | `0xFF0B3C9E` / `0xFFD8E2FF` |
| `FieldOpsExtendedColors.completedContainer` | `Completed` pill & check badge container | `0xFFD1FAE5` / `0xFF0E4431` |
| `FieldOpsExtendedColors.onCompletedContainer` | `Completed` pill & check foreground | `0xFF065F46` / `0xFF8CE9C0` |
| `FieldOpsExtendedColors.overdueContainer` | `Overdue` pill background | `0xFFFFDAD6` / `0xFF7D1D1D` |
| `FieldOpsExtendedColors.onOverdueContainer` | `Overdue` pill warning text & icon | `0xFF8C1D18` / `0xFFFFDAD6` |

---

## 2. Typography & Shape Scale (`Type.kt` & `Shapes.kt`)

### `FieldOpsTypography`
Defines Material 3 `Typography` roles: `displaySmall` (`32.sp`, `fontFeatureSettings = "tnum"`), `headlineMedium` (`26.sp`, `fontFeatureSettings = "tnum"`), `headlineSmall` (`22.sp`, Bold), `titleLarge` (`20.sp`, SemiBold), `titleMedium` (`16.sp`, SemiBold), `titleSmall` (`14.sp`, SemiBold), `bodyLarge` (`16.sp`), `bodyMedium` (`14.sp`), `bodySmall` (`12.sp`), `labelLarge` (`14.sp`, SemiBold), `labelMedium` (`12.sp`, SemiBold), `labelSmall` (`11.sp`, Medium).

### `FieldOpsShapes`
- `extraSmall = RoundedCornerShape(8.dp)`
- `small = RoundedCornerShape(10.dp)`
- `medium = RoundedCornerShape(16.dp)`
- `large = RoundedCornerShape(20.dp)`
- `extraLarge = RoundedCornerShape(28.dp)`

---

## 3. Shared Component Contracts (`FieldOpsChrome.kt` & `TaskUiComponents.kt`)

1. **`FieldOpsTopAppBar`**:
   - Parameters: `title: String`, `modifier: Modifier = Modifier`, `onNavigateBack: (() -> Unit)? = null`, `actions: @Composable RowScope.() -> Unit = {}`, `trailingBadge: (@Composable () -> Unit)? = null`, `centered: Boolean = false`.
   - Colors: `containerColor = MaterialTheme.colorScheme.surface`, `scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow`, `titleContentColor = MaterialTheme.colorScheme.onSurface`, `navigationIconContentColor = MaterialTheme.colorScheme.onSurface`.
2. **`FieldOpsSectionCard`**:
   - Shadowless tonal surface card (`MaterialTheme.colorScheme.surfaceContainerLowest`, `MaterialTheme.shapes.large`, `tonalElevation = 0.dp`) for grouping content cleanly.
3. **`TaskSummaryCard`**:
   - Parameters: `task: TaskListItemUiModel`, `onClick: () -> Unit`, `modifier: Modifier = Modifier`, `onStatusToggle: (() -> Unit)? = null`.
   - Layout: Leading `>= 48.dp` status indicator (`○` To do outline circle, sky-blue `▶` tonal circle for `IN_PROGRESS`, emerald `✓` tonal circle for `COMPLETED`), title (`textDecoration = LineThrough` when `COMPLETED`) + 1-line subtitle, and clean single-line metadata containing:
     - `OverdueBadge` (`▲ Overdue` + due date) when `task.isOverdue`
     - `TaskStatusBadge` (`To do`, `▶ In progress`, `✓ Completed`) when active or completed
     - Priority indicator (`⚑ High` / `Medium` / `Low`) and due date text when not overdue
4. **`CenteredStatusMessage`**:
   - Optional `iconResId: Int? = null` inside a `surfaceContainerHigh` circular tonal container, title (`titleLarge`), message (`bodyMedium`), and pill `Button` CTA (`>= 48.dp` height).
