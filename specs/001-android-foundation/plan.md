# Implementation Plan: Android Application Foundation

**Branch**: `feature/001-android-foundation` | **Date**: 2026-12-16 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `specs/001-android-foundation/spec.md`

## Summary

Establish the `FieldOps Lite` application shell on top of the existing single `:app` module using Jetpack Compose, Material 3, Navigation 3, Hilt (KSP), and MVVM + Clean Architecture. The Home starting screen preserves its readiness header and Refresh control while adding navigation entries to three dedicated placeholder destinations (**Tasks**, **Account**, **Sync Status**). Navigation state mutations live in a pure-Kotlin `AppNavigator` separated from composables, destination loading flows through domain use cases with sealed `AppOutcome` results, and unrecoverable or unknown destinations render a safe recovery screen with both **Try again** and **Return to Home** actions.

## Technical Context

**Language/Version**: Kotlin `2.3.20`, Java 17 toolchain (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`)
**Primary Dependencies**: Jetpack Compose + Material 3 (Compose BOM `2026.03.01`), Navigation 3 (`1.2.2`), Hilt (`2.61` with KSP), `androidx.hilt:hilt-lifecycle-viewmodel-compose` (`1.4.0`), `androidx.lifecycle:lifecycle-viewmodel-navigation3` (`2.11.1`), Kotlin Coroutines (`1.11.0`), Kotlinx Serialization (`1.13.0`) — all already present in `gradle/libs.versions.toml`; zero new dependencies added
**Storage**: N/A for Feature 001 (in-memory/static destination metadata repository only; Room excluded until Feature 002)
**Testing**: JUnit 5 (`5.14.1`), `kotlinx-coroutines-test`, Turbine (`1.2.1`), hand-written fakes (MockK available if needed) for local unit tests; Jetpack Compose UI tests (`androidx.compose.ui:ui-test-junit4`) for UI and Navigation 3 integration tests
**Target Platform**: Android API 28–37 (phones, landscape, foldables, tablets via adaptive Compose layouts)
**Project Type**: Mobile (`:app` single-module Android application)
**Performance Goals**: Instant local shell rendering; state flows use `SharingStarted.WhileSubscribed(5_000)` and avoid blocking main thread
**Constraints**: Pure Kotlin `domain` layer; no Firebase/Room/Compose/Android types in `domain`; no alpha/beta dependencies; no new dependencies; no fake error button on production Home screen; `detekt` deferred until stable Kotlin 2.3 support exists (`AGENTS.md` §12)
**Scale/Scope**: 4 Navigation 3 routes (`HomeKey`, `TasksPlaceholderKey`, `AccountPlaceholderKey`, `SyncStatusPlaceholderKey`), 1 navigation fallback handler, 1 pure-Kotlin `AppNavigator`, domain outcome/destination models + use cases + repository, and unit + Compose UI tests

## Constitution Check

*GATE: Must pass before implementation. Re-checked against `.specify/memory/constitution.md` and `AGENTS.md`.*

| Principle / Gate | Compliance | Notes |
|---|---|---|
| **I. AGENTS.md Is Binding** | PASS | Follows single `:app`, Kotlin/Compose, Navigation 3, Hilt KSP, `minSdk 28`/`targetSdk 37`, Spotless + Lint + JUnit 5 |
| **II. Test-First (NON-NEGOTIABLE)** | PASS | `tasks.md` orders test tasks before implementation tasks with explicit `FR-*` / `US*` test names |
| **III. Clean Architecture Boundaries** | PASS | `presentation -> domain <- data`; `domain` is pure Kotlin (`javax.inject.Inject` only); ViewModels call use cases only |
| **IV. Spec-Driven Scope** | PASS | Strictly limited to foundation shell, 3 placeholder destinations, adaptive layout, light/dark, and recoverable unavailable state |
| **V. Verified Dependencies** | PASS | Uses existing `gradle/libs.versions.toml` versions; adds zero new dependencies; vector drawable used for back icon |
| **VI. Complete Features** | PASS | Covers Loading, Content, Empty, Error/Unavailable states; light/dark + enlarged-font previews; 48dp touch targets; edge-to-edge & adaptive layout |
| **VII. Simplicity** | PASS | Single `:app` module; shared `PlaceholderDestinationScaffold` & `UnavailableDestinationContent` in presentation avoid UI duplication |
| **Quality Gates** | PASS | `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck` run per story & at finish; `detekt` explicitly deferred per `AGENTS.md` |

## Project Structure

### Documentation (this feature)

```text
specs/001-android-foundation/
├── spec.md              # Clarified feature specification
├── plan.md              # This file
└── tasks.md             # TDD task breakdown
```

### Source Code (repository root)

```text
app/src/main/
├── res/
│   ├── drawable/ic_arrow_back.xml
│   └── values/strings.xml
└── kotlin/com/harid/fieldopslite/
    ├── core/
    │   └── common/
    │       └── AppOutcome.kt                                  # Pure Kotlin sealed outcome (Success / Failure)
    ├── navigation/
    │   ├── NavigationKeys.kt                                  # HomeKey, TasksPlaceholderKey, AccountPlaceholderKey, SyncStatusPlaceholderKey
    │   ├── AppNavigator.kt                                    # Pure-Kotlin back stack controller (no duplicate push, safe back, returnToHome)
    │   └── MainNavigation.kt                                  # NavDisplay host + entryProvider + fallback unavailable screen
    └── feature/home/
        ├── domain/
        │   ├── FoundationDestination.kt                       # TASKS, ACCOUNT, SYNC_STATUS
        │   ├── FoundationError.kt                             # DestinationUnavailable, UnexpectedFailure
        │   ├── DestinationRepository.kt                       # Pure Kotlin repository interface
        │   ├── GetHomeStatusUseCase.kt                        # Existing readiness use case
        │   ├── GetHomeDestinationsUseCase.kt                  # Streams foundation destinations
        │   └── LoadDestinationUseCase.kt                      # Streams AppOutcome<FoundationDestination, FoundationError>
        ├── data/
        │   └── DefaultDestinationRepository.kt                # In-memory/local destination repository implementation
        ├── di/
        │   └── HomeModule.kt                                  # @Binds DestinationRepository
        └── presentation/
            ├── HomeUiState.kt                                 # Loading, Content(isReady, destinations), Empty, Error
            ├── HomeUiEvent.kt                                 # Refresh, Retry, OpenDestination
            ├── HomeEffect.kt                                  # One-off NavigateTo effect
            ├── HomeViewModel.kt                               # Uses GetHomeStatusUseCase + GetHomeDestinationsUseCase
            ├── HomeScreen.kt                                  # HomeRoute + stateless adaptive HomeScreen + previews
            ├── PlaceholderDestinationUiState.kt               # Loading, Content(destination), Unavailable(messageResId)
            ├── PlaceholderDestinationUiEvent.kt               # Retry, NavigateBack, ReturnToHome
            ├── PlaceholderDestinationEffect.kt                # NavigateBack, ReturnToHome
            ├── PlaceholderDestinationViewModel.kt             # @HiltViewModel(assistedFactory) + LoadDestinationUseCase
            ├── PlaceholderComponents.kt                       # Shared TopAppBar + AdaptiveContainer + UnavailableDestinationContent
            ├── TasksPlaceholderScreen.kt                      # TasksPlaceholderRoute + stateless screen + light/dark previews
            ├── AccountPlaceholderScreen.kt                    # AccountPlaceholderRoute + stateless screen + light/dark previews
            └── SyncStatusPlaceholderScreen.kt               # SyncStatusPlaceholderRoute + stateless screen + light/dark previews

app/src/test/kotlin/com/harid/fieldopslite/
├── navigation/AppNavigatorTest.kt                             # FR-002, US1, US3 navigation & duplicate prevention tests
└── feature/home/
    ├── domain/
    │   ├── GetHomeDestinationsUseCaseTest.kt                  # FR-001, FR-002
    │   └── LoadDestinationUseCaseTest.kt                      # FR-004, FR-006, US3
    ├── data/
    │   └── DefaultDestinationRepositoryTest.kt                # FR-002, FR-006
    └── presentation/
        ├── HomeViewModelTest.kt                               # FR-001, FR-002, FR-006, US1
        └── PlaceholderDestinationViewModelTest.kt             # FR-004, FR-006, US3 retry & recovery tests

app/src/androidTest/kotlin/com/harid/fieldopslite/
├── navigation/MainNavigationTest.kt                           # FR-001, FR-002, FR-004, US1, US3 forward/back/system-back & fallback tests
└── feature/home/presentation/
    ├── HomeScreenTest.kt                                      # FR-001, FR-003, FR-005, US1, US2
    └── PlaceholderScreensTest.kt                              # FR-002, FR-004, FR-005, US1, US2, US3
```

**Structure Decision**: Keep all foundation shell code within the existing `:app` module under `core/common`, `navigation`, and `feature/home` (which owns the shell landing experience and placeholder routes until Features 003, 004, and 006 introduce dedicated feature packages). Every layer strictly enforces `presentation -> domain <- data`, and navigation mutation logic is isolated in `AppNavigator` so it can be unit-tested independently of Compose.

## Architecture & Behavior Details

1. **Navigation Separation & Duplicate Prevention (`FR-002`, `US1`, `US3`)**:
   - `AppNavigator(private val backStack: MutableList<NavKey>)` exposes `navigateTo(destination: NavKey)`, `navigateBack(): Boolean`, and `returnToHome()`.
   - `navigateTo` checks `backStack.lastOrNull() != destination` before appending, preventing duplicate entries on rapid double-taps or retries.
   - `navigateBack` removes the top entry only when `backStack.size > 1`, keeping `HomeKey` as the safe root.
   - `returnToHome` trims the stack back to `[HomeKey]` (or resets to `[HomeKey]` if `HomeKey` is absent).
   - `MainNavigation` uses `NavDisplay` with `rememberNavBackStack(HomeKey)`, `rememberSaveableStateHolderNavEntryDecorator()`, `rememberViewModelStoreNavEntryDecorator()`, and `entryProvider(fallback = { key -> ... })` rendering `UnavailableDestinationScreen` for any unresolvable `NavKey`.
   - `MainNavigation` exposes a clean composable parameter/default (`initialBackStack` / route slots) so `MainNavigationTest` can verify both real `MainActivity` launch + system Back (`createAndroidComposeRule<MainActivity>()`) and an unknown-`NavKey` fallback scenario cleanly without adding `hilt-android-testing`.

2. **Safe Destination Loading & Retry (`FR-004`, `FR-006`, `US3`)**:
   - `LoadDestinationUseCase(destination)` returns `Flow<AppOutcome<FoundationDestination, FoundationError>>`.
   - `PlaceholderDestinationViewModel` uses `@HiltViewModel(assistedFactory = Factory::class)` with `@Assisted destination: FoundationDestination`, emitting `Loading` then `Content` or `Unavailable(R.string.destination_unavailable_message)` using `SharingStarted.WhileSubscribed(5_000)`.
   - `PlaceholderDestinationUiEvent.Retry` re-triggers the `MutableSharedFlow` via `flatMapLatest`, reloading the destination in-place without mutating `backStack` (zero duplicate navigation entries).
   - No fake error simulation button is added to the production Home screen; failure and recovery paths are verified through `LoadDestinationUseCase` / fake repository in unit tests, `MainNavigationTest` / `PlaceholderScreensTest`, and Compose previews.

3. **Adaptive Layout & Accessibility (`FR-003`, `FR-005`, `US2`)**:
   - `HomeScreen` and placeholder screens wrap content in a scrollable, `BoxWithConstraints`-driven adaptive container: single-column full-width cards below `600.dp` width, centered two-column or `840.dp`-max-width layout at `600.dp` and above.
   - All buttons and destination cards meet `48.dp` minimum touch height (`defaultMinSize(minHeight = 48.dp)`), use Material 3 typography and color tokens for light/dark themes, use string resources for all user-visible text, and include `contentDescription` on back navigation icons.
   - Each screen provides `@Preview` functions for light, dark, and enlarged font scale (`fontScale = 1.5f`) across primary states.

## Complexity Tracking

No Constitution violations. Zero new dependencies or extra Gradle modules introduced.
