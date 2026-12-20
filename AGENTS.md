# AGENTS.md

Rules for AI coding agents working in this repository. Follow them strictly. If a rule conflicts with a task, stop and ask instead of improvising.

This file defines **HOW** we build (architecture, libraries, testing, quality). Spec Kit artifacts define **WHAT** we build (see section 3). Both must be satisfied.

## 1. Project

- App name: `FieldOps Lite`
- Application ID / base package: `com.harid.fieldopslite`
- `minSdk`: `28` · `targetSdk` / `compileSdk`: `37` (latest stable)
- Language: Kotlin only. UI: Jetpack Compose only (no XML layouts, no Fragments).
- Modules: single `:app` module for now, structured so features can be split into modules later without rewrites.

## 2. Stack

| Area | Choice |
|---|---|
| Architecture | MVVM + Clean Architecture (presentation / domain / data) |
| UI | Jetpack Compose + Material 3 (via Compose BOM) |
| Navigation | **Navigation 3** (`androidx.navigation3`), NOT Navigation Compose / NavController |
| Async | Kotlin Coroutines + Flow |
| DI | Hilt (KSP, not kapt) |
| Local DB | Room (only when a feature needs persistence) |
| Background Work | WorkManager (only when a feature needs background sync / retries) |
| Backend | Firebase (via Firebase BoM) |
| Testing | TDD: JUnit 5 (local), fakes/MockK, Turbine, kotlinx-coroutines-test |
| Build | Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`), KSP |

## 3. Spec Kit workflow (spec-driven development)

This project uses Spec Kit (`.specify/` in the repo, with global skills in `~/.gemini/config/skills/speckit-*`):

- `.specify/memory/constitution.md` — project principles. Read it first.
- `specs/<NNN-feature-name>/` — per-feature `spec.md`, `plan.md`, `tasks.md`, plus `research.md`, `data-model.md`, `contracts/`, `quickstart.md` when present.

Rules:

- Before writing any code, read the constitution and the active feature's `spec.md`, `plan.md` and `tasks.md`. Work only on the active feature and the task you were given.
- `spec.md` is tech-agnostic (what and why). `plan.md` is the technical design and MUST conform to this file. If a plan contradicts this file, or the constitution, stop and tell me; do not silently pick one.
- Implement strictly from `tasks.md`, in order, **one task at a time**. Mark a task complete in `tasks.md` only after its tests pass and the definition of done (section 12) is met.
- Tasks follow TDD: the test task comes before its implementation task. If `tasks.md` lists implementation before tests, reorder or ask.
- Do not add behavior that is not in the spec. Do not edit `spec.md`, `plan.md` or the constitution on your own; propose the change and wait for approval.
- If a requirement is ambiguous or missing, stop and recommend running `/speckit-clarify` (or ask me) instead of guessing.
- Traceability: name tests after the requirement or user story they verify (for example `FR-003`, `US2`) so each spec requirement maps to at least one test.
- After finishing a feature, recommend `/speckit-analyze` to check spec, plan and tasks for consistency.

## 4. Dependency and version policy

- **Official supported libraries only**: Always use official, vendor-supported, recommended libraries and packages (AndroidX/Jetpack, official `kotlinx.*`, Google Hilt, Firebase, Material 3, and standard JDK/Kotlin APIs). Do not introduce unofficial, unmaintained, or community alternatives when an official supported package exists.
- NEVER write library versions from memory. Before adding or changing a dependency, look up the latest **stable** version on the official release page (`developer.android.com/jetpack/androidx/releases`, Firebase release notes, Maven Central/Google Maven) and put it in `gradle/libs.versions.toml`.
- Stable releases only. No alpha/beta/RC without my explicit approval. (Example: Navigation 3 stable is the 1.2.x line; 1.3.0 alphas are off limits.)
- Use BOMs for Compose and Firebase. Use KSP for Hilt and Room.
- Do not add any new dependency without asking me first and stating why.
- Do not use deprecated APIs. If a lint or compiler warning says deprecated, fix it with the replacement the docs recommend.
- When unsure about an Android API or pattern, use the `android-cli` skill / Android Knowledge Base and the official Android skills before guessing.

## 5. Architecture: MVVM + Clean Architecture

Package-by-feature. Inside each feature there are three layers:

```text
app/src/main/kotlin/com/harid/fieldopslite/
  core/                    # shared code only: designsystem, common, dispatchers, network, database
  feature/<name>/
    presentation/          # MVVM: Screen composables, UiState, UiEvent, ViewModel, UI mappers
    domain/                # pure Kotlin: models, use cases, repository interfaces
    data/                  # repository impls, Room entities/DAOs, Firebase data sources, DTOs, mappers
    di/                    # Hilt modules for this feature (@Binds repositories, @Provides data sources)
  navigation/              # route keys (NavKey), NavDisplay host
```

### The dependency rule
- `presentation -> domain <- data`. Both outer layers depend on `domain`; `domain` depends on nothing.
- `domain` is pure Kotlin: no Android, Compose, Firebase, Room, Hilt-specific or serialization-framework types. Only `javax.inject.Inject` on use cases is allowed.
- `presentation` never imports from `data`. `data` never imports from `presentation`.
- Features do not import another feature's `data` or `presentation`. Cross-feature needs go through `domain` interfaces or `core`.

### Domain layer
- **Models**: immutable data classes representing business concepts, independent of DTOs, Room entities and UI state.
- **Use cases**: one class per business action, single responsibility, `@Inject constructor(...)`, exposed via `operator fun invoke(...)`. Return `Flow` for streams and `suspend` for one-shot work. ViewModels depend on use cases, never directly on repositories.
- **Repository interfaces** live in `domain`; implementations live in `data`.
- **Errors**: model expected failures as a sealed result/error type in `domain` (for example `Result<T, DomainError>` or a sealed class). Do not leak `FirebaseException`, `SQLiteException`, or HTTP exceptions upward. Never use exceptions for normal control flow.

### Data layer
- Repository implementations are the single source of truth. Offline-first when Room is present: UI reads from Room; the repository syncs from Firebase into Room.
- Data sources (`RemoteDataSource`, `LocalDataSource`) are interfaces injected by Hilt so they can be faked in tests.
- Separate DTOs (Firebase), entities (Room) and domain models. Write explicit mappers (`toDomain()`, `toEntity()`), in the data layer.
- Catch framework exceptions here and map them to domain errors.

### Presentation layer (MVVM)
- **View** = composables. **ViewModel** = state holder and the only thing the View talks to. **Model** = domain models via use cases.
- Each screen has: `XUiState` (one immutable data class or sealed interface), `XUiEvent` (sealed interface of user actions), and `XViewModel`.
- The ViewModel exposes a single `StateFlow<XUiState>` and a single entry point `onEvent(event: XUiEvent)`. One-off effects (navigation, snackbar) go through a `Channel`/`SharedFlow` consumed once, or are modelled as state the UI consumes and acknowledges.
- ViewModels hold no `Context`, `Activity`, `Resources`, or Compose types. Map domain errors to UI messages through string resource IDs or a UI text wrapper, not hardcoded strings.
- Map domain models to UI models in the presentation layer when the screen needs a different shape.

### Hilt wiring
- Use cases and ViewModels use constructor injection. Repository bindings use `@Binds` in a `di` module in the feature's data side, installed in `SingletonComponent` (or the narrowest suitable component).
- Provide dispatchers, Firebase instances and the Room database from `core` or `di` modules only.

## 6. Compose rules

- Screens are split into a stateful route composable (gets the ViewModel, collects state, handles effects) and a stateless screen composable (takes `UiState` and lambdas). Only the stateless one gets previews and UI tests.
- Collect state with `collectAsStateWithLifecycle()`. Never call `collect` directly in a composable body.
- Hoist state. Composables take immutable/stable parameters, `modifier: Modifier = Modifier` as the first optional parameter, and lambdas for events.
- No business logic, no use case calls, no Firebase/Room in composables.
- Use Material 3 theme tokens. No hardcoded colors, text sizes or strings; user-visible text goes in `strings.xml`.
- Every screen has `@Preview`s for the main states (loading, content, empty, error), light and dark.
- Accessibility: `contentDescription` for non-decorative images and icons, minimum 48dp touch targets, readable at large font scale.
- Support edge-to-edge and adaptive window sizes. Do not assume phone portrait only.
- Use stable keys in lazy lists. Avoid heavy work during composition.
- **Design-system & cross-component UI parity**: All screens—including placeholders, fallback views, and secondary flows—must stay visually aligned across every surface and chrome element: consistent `FieldOpsTopAppBar` alignment, elevated tonal `NavigationBar` / `NavigationRail` (`surfaceContainerLowest` with hairline `outlineVariant` divider and `primary`/`primaryContainer` active styling), pill (`MaterialTheme.shapes.extraLarge`) primary and outlined CTAs, tonal `surfaceContainerLowest` overlays (`AlertDialog`, `DatePickerDialog`, `DropdownMenu`), and sticky bottom docks, verified via `android preview render` across Light, Dark, Large Font, and Expanded states.

## 7. Navigation 3 rules

- Routes are `@Serializable` types implementing `NavKey` (`data object` for no arguments, `data class` for arguments).
- The back stack is app-owned state: `rememberNavBackStack(...)`. Navigate by adding/removing keys. No `NavController`, no `NavHost`, no string routes.
- Use `NavDisplay` with an `entryProvider { entry<Route> { ... } }`.
- Add `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()` to `entryDecorators` so ViewModels are scoped to each `NavEntry`.
- Obtain ViewModels inside the entry with `hiltViewModel()` (artifact `androidx.hilt:hilt-lifecycle-viewmodel-compose`). To pass a route key into a ViewModel, use Hilt assisted injection: `@HiltViewModel(assistedFactory = ...)`, `@AssistedInject`, `@Assisted`, and the `creationCallback` in `hiltViewModel`.
- Screens receive navigation as lambdas (`onNavigateToX`). Only the navigation host touches the back stack.
- Return results between screens with Navigation 3's result APIs, not global singletons.

## 8. Coroutines and Flow rules

- Never use `GlobalScope`. ViewModels use `viewModelScope`.
- Inject dispatchers through an interface (`DispatcherProvider` or qualifiers). Never hardcode `Dispatchers.IO/Default` in classes under test.
- Suspend functions must be main-safe: the function that does blocking work switches dispatcher itself.
- Never swallow `CancellationException`. Rethrow it when catching `Exception`.
- Expose `StateFlow` from ViewModels (`stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`) built from cold flows returned by use cases.
- Wrap Firebase listeners with `callbackFlow` + `awaitClose`; wrap one-shot Firebase tasks with `await()`.
- Use `flowOn`, `distinctUntilChanged`, `combine`, `flatMapLatest` deliberately. No nested `launch` inside `collect` without a reason.

## 9. Room rules (when persistence is needed)

- Entities and DAOs live in `data`. DAOs return `Flow` for observable queries and `suspend` for writes.
- Export schemas, and write a migration + migration test for every schema change. No destructive migration in release.

## 10. Firebase rules

- Use the Firebase BoM and the main (non `-ktx`) artifacts per current Firebase docs.
- All Firebase access is behind a data source interface in `data`. Firebase types never leave `data`.
- Never commit secrets, keystores, or service-account files. `google-services.json` handling follows project convention; ask if unsure.
- Security Rules and App Check are part of the feature, not an afterthought. Flag any feature that would need them.

## 11. TDD workflow (mandatory)

For every task from `tasks.md`:

1. **Red**: write a failing test first and run it to confirm it fails for the right reason.
2. **Green**: write the minimum code to pass.
3. **Refactor**: clean up with tests green.
4. Commit after each green step with a clear message that references the task id.

What to test per layer:
- **Domain**: use cases with fake repositories. Pure, fast, no Android.
- **Data**: repositories with fake data sources and an in-memory Room database; mapper tests; error-mapping tests.
- **Presentation**: ViewModel tests asserting `UiState` sequences with Turbine for each `UiEvent`.
- **UI**: Compose tests on the stateless screen composables.

Test rules:
- Local unit tests: JUnit 5 (via the `de.mannodermaus.android-junit5` Gradle plugin), kotlinx-coroutines-test (`runTest`, `StandardTestDispatcher`, `MainDispatcherExtension`), Turbine, MockK only where a fake is impractical.
- Prefer hand-written **fakes** over mocks.
- Compose UI tests and instrumented tests use JUnit 4 rules (`createComposeRule` / `createAndroidComposeRule`, Hilt test rule) because the Android test runner requires it.
- One behavior per test, descriptive names. No `Thread.sleep`, no real network, no real Firebase in unit tests.
- Never delete or weaken a test to make it pass. If a test is wrong, explain why and fix it deliberately.

## 12. Definition of done

A task is done only when ALL pass, and you have run them (not assumed) — use `./gradlew.bat` on Windows or `./gradlew` on Unix:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew spotlessCheck
./gradlew detekt        # once configured (not yet configured: Detekt 1.x lacks Kotlin 2.3 support; 2.x is alpha)
```

Also: tests were written first, layer boundaries respected (no forbidden imports), previews exist for new screens, no new warnings, the task is ticked in `tasks.md`. If a command is not configured yet, say so and propose adding it instead of skipping silently.

## 13. How to work

- One task at a time. Show a short plan first for anything touching more than ~3 files.
- Match existing code style and naming. Do not refactor unrelated code in the same change.
- If requirements are ambiguous, ask a concise question before coding.
- When you finish, report: task id, what changed, tests added, commands run with results, and anything you were unsure about.

## 14. Never do

- Never use kapt, LiveData, RxJava, AsyncTask, `findViewById`, or Fragments.
- Never use Navigation Compose / `NavController` in this project.
- Never put Android framework, Firebase, Room or Compose types in `domain`.
- Never let a ViewModel call a repository or data source directly; go through use cases.
- Never hardcode dependency versions from memory or use pre-release versions without approval.
- Never skip the failing-test-first step, and never implement outside the active spec and task.
