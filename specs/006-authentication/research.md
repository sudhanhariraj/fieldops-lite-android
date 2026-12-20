# Research: Feature 006 — Authentication and Account Management

## Decision 1: Official Firebase Auth Dependencies Without Unused Providers or Config Lock-In
- **Decision**: Add official stable Firebase Android BoM (`com.google.firebase:firebase-bom:35.3.0` from [Firebase Android SDK Release Notes](https://firebase.google.com/support/release-notes/android)) + main non-`-ktx` module `com.google.firebase:firebase-auth`, plus official Kotlin Coroutines Play Services integration (`org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0`, matching `coroutines = "1.11.0"` already in `gradle/libs.versions.toml`) to wrap one-shot Firebase `Task<T>` calls cleanly with `.await()`. Do **not** add Google Sign-In, Android Credential Manager, or the `com.google.gms.google-services` Gradle plugin while `app/google-services.json` is absent.
- **Rationale**: Satisfies `AGENTS.md` §4 (official stable versions, no `-ktx`, no unrequested providers), `AGENTS.md` §8 (`await()` and `callbackFlow` + `awaitClose`), and ensures the app compiles cleanly, passes CI, and runs all unit/UI tests even without `app/google-services.json` (which must remain gitignored). When `google-services.json` and the plugin are added later, `FirebaseApp.getApps(context)` is automatically populated by Firebase's init provider with zero code changes.
- **Alternatives considered**: Applying `com.google.gms.google-services` now (breaks local/CI builds without a committed `google-services.json`) or custom `suspendCancellableCoroutine` wrappers instead of `kotlinx-coroutines-play-services` (redundant reimplementation of official `Task.await()`).

## Decision 2: Missing Firebase Configuration (`app/google-services.json`) Safe Fallback
- **Decision**: Inside `FirebaseAuthRemoteDataSource`, resolve `FirebaseApp.getApps(context).firstOrNull()?.let { FirebaseAuth.getInstance(it) }` (never calling zero-arg `FirebaseAuth.getInstance()` unconditionally). When no `FirebaseApp` is initialized:
  - `isConfigured` is `false`.
  - `observeAuthState()` immediately emits `AuthSession.Unauthenticated` (no crash, keeping `OwnerScope.DeviceLocal` active).
  - `signInWithEmail`, `registerWithEmail`, and `sendPasswordResetEmail` return `AppOutcome.Failure(AuthError.FirebaseNotConfigured)` without throwing.
  - `signOut()` returns `AppOutcome.Success(Unit)`.
- **Rationale**: Directly fulfills user constraint #4 and `FR-011` cleanly across launch, Account screen, Settings, CI, and emulator tests.

## Decision 3: Offline Logout, Pending-Change Confirmation, and Strict Partition Isolation
- **Decision**:
  - Replace `DeviceLocalOwnerScopeProvider` binding in DI with `SessionOwnerScopeProvider` observing `AuthRepository.observeSession()`: mapping `Authenticated(account)` -> `OwnerScope.Account(account.userId)`, and `Loading` / `Unauthenticated` / `SessionExpired` -> `OwnerScope.DeviceLocal`.
  - `FirebaseAuthRemoteDataSource.signOut()` invokes `firebaseAuth.signOut()` under `DispatcherProvider.io` (Android's `FirebaseAuth.signOut()` clears local cached credentials synchronously offline without requiring network access).
  - Neither `signOut()`, `SessionOwnerScopeProvider`, nor any auth layer clears, migrates, or modifies Room task/outbox tables.
  - `AccountViewModel` observes `ObservePendingChangesUseCase(OwnerScope.Account(userId))` when authenticated; if `pendingChanges.size > 0` when Sign Out is tapped, it opens a confirmation `AlertDialog` warning with the exact pending-change count before invoking `SignOutUseCase`.
- **Rationale**: Enforces Feature `002` `FR-012`–`FR-016` and Feature `006` `FR-006`–`FR-008`: offline logout always works cleanly, signed-out accounts retain their offline queue and cached tasks safely locked inside their isolated `OwnerScope.Account` partition, and subsequent sign-ins by any other user never see prior users' tasks or pending changes.

## Decision 4: Client-Side Validation & Password-Reset Error Mapping
- **Decision**: Pure-Kotlin `AuthValidator` validates emails using an explicit RFC-style regex + blank/length checks (zero `android.util.Patterns` Android dependency inside `domain`), password non-blank (`signIn`), password minimum 6 chars + confirmation match (`register`), and email validation for `"Forgot password?"`. Inside `data`, `AuthErrorMapper` maps `FirebaseAuthException`, `FirebaseNetworkException`, and `FirebaseTooManyRequestsException` strictly to sealed `AuthError` subtypes without exposing Firebase error codes or stack traces to UI.
- **Rationale**: Keeps `domain` pure Kotlin (`AGENTS.md` §5, `constitution.md` Principle III) and guarantees password-reset validation/network/service errors produce safe, localized user guidance (`SC-004`).

## Decision 5: Security Rules & Firebase App Check Note (`AGENTS.md` §10)
- **Decision**: Document in `plan.md` that before connecting a live Firebase project and shipping sync (`007`–`008`), Firebase Console configuration must enable Email/Password provider, Email Enumeration Protection (recommended), password complexity policy, and App Check enforcement.
