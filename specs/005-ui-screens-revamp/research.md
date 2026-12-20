# Research: Feature 005 — Modern UI Revamp for Core Screens

## Decision 1: Connected Button Groups for Priority & Status Selectors
- **Decision**: Use Material 3 `SingleChoiceSegmentedButtonRow` + `SegmentedButton` + `SegmentedButtonDefaults` (from `androidx.compose.material3` already provided by Compose BOM `2026.03.01`), wrapped in a reusable `FieldOpsSegmentedSelector` component in `FieldOpsChrome.kt`.
- **Rationale**: Official Material 3 segmented button group satisfies Connected Button Group design in the approved mockups without adding experimental or pre-release libraries, enforces uniform option widths, exposes `Role.RadioButton` accessibility semantics, and guarantees `>= 48dp` minimum height cleanly on both `TaskDetailScreen` (Status switcher) and `TaskFormScreen` (Priority & Status groups).
- **Alternatives considered**: Custom `Row` of `FilterChip`s (lacks connected pill geometry) or adding alpha Material3 Expressive `ButtonGroup` APIs (prohibited by `AGENTS.md` §4 stable-release policy).

## Decision 2: Soft Tonal Borderless Text Fields & Sticky Keyboard-Aware CTA on Task Form
- **Decision**: Use Material 3 `TextField` with `MaterialTheme.shapes.large` (`16.dp`), `surfaceContainerLow` container fill, and `Color.Transparent` indicator lines placed directly on the `surface` canvas inside a vertically scrollable upper pane (`Modifier.weight(1f).verticalScroll(rememberScrollState())`), paired with a docked sticky bottom `Surface` holding the full-width `Save task` pill button inside a parent container using `Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()`.
- **Rationale**: Follows `edge-to-edge` skill guidance (avoiding double IME padding since `MainActivity` calls `enableEdgeToEdge()`, `AndroidManifest.xml` uses `adjustResize`, and `Scaffold` default `contentWindowInsets` excludes IME), removes harsh double-boxed card/input outlines, and keeps `Save task` reachable above both navigation bars and the soft keyboard.
- **Alternatives considered**: `OutlinedTextField` inside an outer card (explicitly rejected by user feedback as "double-boxed"), or placing `Save task` in `Scaffold.bottomBar` without IME consumption (causes keyboard overlap).

## Decision 3: Deterministic Time Handling for Overdue & Quick Due-Date Chips
- **Decision**:
  - Extend `DashboardSummary` (pure Kotlin in `domain`) with `val overdueCount: Int = 0` computed inside `ObserveDashboardSummaryUseCase` via `TimeProvider`.
  - Inject `TimeProvider` into `TaskDetailViewModel` to compute `TaskDetailUiModel.isOverdue` and into `TaskFormViewModel` to expose `TaskFormUiState.referenceDate` for `Today`, `Tomorrow`, and `Next week` (`+7` days) quick chips.
- **Rationale**: Preserves `AGENTS.md` §8 testability and `constitution.md` Principle VI (no wall-clock reads inside UI composition; deterministic unit & UI tests).
- **Alternatives considered**: Calling `LocalDate.now()` directly inside composables (harder to test deterministically at midnight boundaries).

## Decision 4: Task List Search Pill, Unclipped Filters, Sort Clarity, and Hidden Scrollbars
- **Decision**:
  - Embedded pill search bar using `TextField` shaped with `CircleShape` on `surfaceContainerHigh` with transparent indicator borders and one-tap clear button.
  - Replace padded horizontal `Row` filters with an edge-to-edge `LazyRow` using `contentPadding = PaddingValues(horizontal = FieldOpsDimens.SpacingLg)` so chips never clip at container margins, and use standard `LazyVerticalGrid` / `LazyRow` without custom visible scrollbar indicators.
  - Surface explicit active sort order directly below the filters (task count + active sort trigger pill showing active ordering & direction indicator, with checkmark on the selected `DropdownMenuItem`).
- **Rationale**: Directly resolves user feedback on filter clipping, scrollbar chrome distraction, and ambiguous sort-order feedback while following `jetpack-compose-performance` lazy-layout rules (`key` + `contentType` + `rememberLazyGridState()` / `rememberLazyListState()`).
- **Alternatives considered**: Persistent inline sort chips (crowded at `2.0f` font scale on narrow phones).
