# Feature Specification: Authentication and Account Management

**Feature Branch**: `feature/006-authentication`
**Created**: 2026-12-15
**Status**: Clarified
**Input**: Let users establish and manage an authenticated account while preserving strict isolation of locally stored task data and pending changes.

## Clarifications

### Session 2026-12-20

- Q: Which authentication method(s) and recovery flow should Feature 006 support? -> A: Email and password registration and sign-in, plus Firebase password-reset emails via a `"Forgot password?"` flow. Google Sign-In and other OAuth providers are out of scope for Feature 006.
- Q: How should logout behave when an account has unsynchronized pending local changes? -> A: Allow sign-out anytime, including offline. If the active account has unsynchronized pending changes, display a confirmation warning showing the exact pending-change count before completing sign-out. On confirmation, retain all account tasks, tombstones, and outbox changes safely inside that account's isolated `OwnerScope.Account` local partition; signing out MUST NEVER delete, reassign, or expose another account's cached tasks or pending changes to the device-local partition or the next signed-in user.
- Q: How should unauthenticated launch behave and is account deletion in scope? -> A: Preserve offline-first launch using `OwnerScope.DeviceLocal` (per Feature 002 FR-013; no login gate). Replace the Account placeholder with a functional Account screen supporting registration, sign-in, password reset, active session details, and sign-out, while showing live account status in Settings. Defer account deletion until remote sync/deletion lifecycle features (`007`–`008`).
- Q: How should Firebase Authentication dependencies and missing `app/google-services.json` be handled? -> A: Use the official stable Firebase BoM and Firebase Authentication dependency behind `AuthRemoteDataSource` (no Google Sign-In, Credential Manager, or extra providers), with a safe unconfigured fallback when `app/google-services.json` is absent so app launch, CI, unit tests, and emulator UI tests remain buildable and runnable without committing Firebase config or secrets.

## User Scenarios & Testing

### User Story 1 - Create an account, sign in, and reset password (Priority: P1)

As a field user, I can register with email and password, sign in to an existing account, or request a password-reset email when offline/unconfigured states are handled safely, so I can authenticate my identity for upcoming synchronization features.

**Why this priority**: A verified email/password identity is required before user-scoped remote data access in Features `007`–`008`.

**Independent Test**: Exercise registration, sign-in, password reset, client-side validation errors, provider/network errors, and missing Firebase configuration fallback on domain use cases, ViewModels, and the Account UI using fakes.

**Acceptance Scenarios**:

1. **Given** valid registration details and configured authentication service, **When** I submit registration, **Then** an account is created, the active session becomes authenticated for that account ID, and active task scope switches to `OwnerScope.Account(accountId)`.
2. **Given** valid credentials for an existing account, **When** I sign in, **Then** the authenticated session becomes active while `DeviceLocal` tasks remain untouched and isolated in `DeviceLocal`.
3. **Given** an invalid email, weak/blank password, mismatched registration confirmation, invalid credentials, network failure, rate limit, or missing Firebase configuration, **When** I submit sign-in, registration, or `"Forgot password?"` reset, **Then** the app maps the failure to a safe user-readable message without leaking provider exceptions and lets me retry.

### User Story 2 - Restore session, sign out offline safely, and handle expiration (Priority: P1)

As a field user, my valid session restores on relaunch, expired sessions stop protected remote work safely, and I can sign out even offline without losing locally cached work—seeing a clear pending-change warning first when unsynchronized edits exist.

**Why this priority**: Field workers frequently change shifts or connectivity states and must never lose queued offline work on sign-out or session timeout.

**Independent Test**: Verify session restoration on cold start, expired-session detection blocking protected remote actions, offline logout with zero vs. non-zero pending outbox changes, confirmation warning count accuracy, and return to `DeviceLocal` scope.

**Acceptance Scenarios**:

1. **Given** an active prior session, **When** the app launches, **Then** the authenticated session and `OwnerScope.Account(accountId)` restore automatically without requiring re-login; when no session exists, launch opens directly into offline-first `OwnerScope.DeviceLocal` without a login gate.
2. **Given** an authenticated account with `N > 0` unsynchronized pending outbox changes and network unavailable, **When** I request sign-out, **Then** a confirmation dialog warns me that `N` pending changes remain unsynchronized; upon confirmation, sign-out succeeds offline and returns active navigation/scope to signed-out `DeviceLocal`.
3. **Given** a signed-out transition completed (`User Story 2 Scenario 2`), **When** inspecting local storage for that account, **Then** **signing out MUST NOT delete, purge, or clear that account's local tasks, tombstones, or pending outbox changes**—they remain preserved in that account's isolated `OwnerScope.Account` partition.
4. **Given** an authenticated session expires or is revoked, **When** the app detects expiration, **Then** protected remote operations are blocked (`AuthSession.SessionExpired`), protected account state is hidden from active views, and Settings/Account prompt the user to re-authenticate safely.

### User Story 3 - Keep accounts and device-local tasks strictly isolated (Priority: P1)

As a user sharing a device or switching accounts, signing out or switching between accounts and `DeviceLocal` never exposes, mixes, or mutates another account's cached tasks or pending changes.

**Why this priority**: Cross-account data exposure or mutation is a critical privacy and integrity failure.

**Independent Test**: Seed tasks and pending outbox operations under `DeviceLocal`, Account A, and Account B; exercise `A -> Sign out -> DeviceLocal -> Sign in B -> Sign out -> Sign in A` across repository, `OwnerScopeProvider`, and ViewModel/UI tests verifying zero data or outbox leakage.

**Acceptance Scenarios**:

1. **Given** Account A has cached tasks and pending outbox operations, **When** Account A signs out and Account B signs in on the same device, **Then** **Account B MUST NEVER see or mutate Account A's cached tasks, tombstones, or pending operations**, and Account A's data stays intact in Account A's partition for when Account A signs back in.
2. **Given** pre-sign-in tasks exist in `DeviceLocal`, **When** Account A signs in, **Then** `DeviceLocal` tasks remain in `DeviceLocal`, never automatically transfer into Account A's partition, and never generate remote outbox operations.

### User Story 4 - Manage authentication cleanly from Settings and Account screen (Priority: P2)

As a field worker, I see my live account status in Settings and can navigate to the modernized Cobalt-Blue Account screen to sign in, create an account, send a password reset email, inspect my signed-in account details, or sign out.

**Why this priority**: Replaces the `AccountPlaceholderScreen` and `Unavailable` Settings badge cleanly within the Feature `004`–`005` Material 3 design system.

**Independent Test**: Verify Settings Account card status (`Signed out · Local only` vs. authenticated email / unconfigured status) and Account screen state transitions across signed-out (`Sign in` / `Register` / `Forgot password?`), signed-in (`Session summary` / `Pending changes count` / `Sign out` confirmation), session-expired, unconfigured-Firebase, dark theme, large font, and compact/expanded layouts.

**Acceptance Scenarios**:

1. **Given** Settings is opened while signed out or unconfigured vs. signed in, **When** Settings renders, **Then** the Account card displays live account status (no longer `"Unavailable"`) and opens the functional Account screen while Sync Status keeps its Feature `008` placeholder badge.
2. **Given** the Account screen is opened when Firebase configuration (`app/google-services.json`) is absent, **When** rendering or submitting auth forms, **Then** an understandable configuration-unavailable banner/error appears without crashing, while local offline task workflows on Dashboard and Tasks remain fully usable.

## Requirements

### Functional Requirements

- **FR-001**: The app MUST support email and password account registration, email and password sign-in, password-reset email requests (`"Forgot password?"`), sign-out, reactive authentication-session observation, and session restoration across app restarts.
- **FR-002**: Domain validation MUST validate email format, password presence/minimum length, and confirmation password equality on registration, returning structured domain error outcomes (`AppOutcome.Failure<AuthError>`) for invalid input and expected auth/network/rate-limit/unconfigured failures.
- **FR-003**: Credentials MUST NOT be persisted in plaintext by the app or embedded in source code, and `app/google-services.json` or Firebase secrets MUST NOT be committed to the repository.
- **FR-004**: App launch MUST remain offline-first in `OwnerScope.DeviceLocal` with no mandatory login gate; Settings MUST surface live account status, and the Account screen (replacing the Account placeholder) MUST adapt to signed-out, signed-in, session-expired, and unconfigured states.
- **FR-005**: Session expiration (`SessionExpired`) MUST prevent further protected remote actions until re-authentication succeeds and prompt the user in Account/Settings without discarding isolated local account records.
- **FR-006**: `OwnerScopeProvider` MUST dynamically reflect the active session (`OwnerScope.Account(userId)` when authenticated; `OwnerScope.DeviceLocal` when signed out or expired), so all task queries and outbox records remain strictly scoped to the active owner.
- **FR-007**: Offline sign-out MUST always be permitted; when the authenticated account has `> 0` unsynchronized pending outbox changes, requesting sign-out MUST present a confirmation dialog showing the pending-change count before completing sign-out.
- **FR-008**: Signing out MUST NOT delete, clear, or reassign the signed-out account's local tasks, tombstones, or pending outbox operations; the next signed-in user (and signed-out `DeviceLocal` state) MUST NEVER see or access a previous user's cached tasks or pending changes, and `DeviceLocal` tasks MUST NEVER be automatically claimed or uploaded on sign-in.
- **FR-009**: Firebase Authentication SDK calls (`firebase-auth`) and exception types (`FirebaseAuthException`, `FirebaseNetworkException`, etc.) MUST remain strictly behind `AuthRemoteDataSource` in `data` and MUST NEVER leak into `domain` or `presentation`.
- **FR-010**: All authentication flows, error mappings (including password-reset errors and missing Firebase configuration), offline logout pending-change warnings, and cross-account isolation MUST be covered by automated unit and UI tests.
- **FR-011**: `AuthRemoteDataSource` MUST detect missing Firebase configuration (`google-services.json` absent / default `FirebaseApp` uninitialized) safely without crashing on startup or auth actions, returning `AuthError.FirebaseNotConfigured` so build, CI, unit tests, and emulator UI tests run cleanly with no Firebase setup required.
- **FR-012**: Authentication UI screens (`AccountScreen` and `SettingsScreen`) MUST follow Feature `004`–`005` Cobalt-Blue Material 3 design system tokens, `FieldOpsTopAppBar`, `FieldOpsSectionCard`, borderless tonal inputs, `FieldOpsSegmentedSelector` (or mode toggle), `>= 48dp` touch targets, `imePadding()`, light/dark/large-font/expanded previews, and update `specs/README.md` inside the Feature `006` PR.

### Edge Cases

- Missing `app/google-services.json` (uninitialized `FirebaseApp`) during launch, Settings observation, registration, sign-in, password reset, and sign-out.
- Password-reset requested with malformed email, unknown/unregistered email, rate-limited (`ERROR_TOO_MANY_REQUESTS`), or offline network error.
- Logout requested offline while `pendingCount > 0` vs. `pendingCount == 0`, and cancelling logout from the confirmation dialog.
- Switching `DeviceLocal` -> Account A (seed tasks + outbox) -> Logout -> `DeviceLocal` -> Account B (seed tasks + outbox) -> Logout -> Account A without any cross-partition leakage or data loss.
- Session expires or remote token revokes while task queries or sync status are observed.
- Repeated form submissions (`isSubmitting` guard) and process death/recreation preserving `AccountKey` navigation and form drafts.

### Key Entities

- **AccountIdentity**: Immutable domain model `{ userId: String, email: String, displayName: String? }` identifying a verified remote account.
- **AuthSession**: Sealed domain model representing `Loading` / `Unauthenticated` / `Authenticated(account: AccountIdentity)` / `SessionExpired(email: String?)`.
- **AuthError**: Sealed domain error hierarchy covering validation (`BlankEmail`, `InvalidEmail`, `BlankPassword`, `WeakPassword`, `PasswordsDoNotMatch`), service/network (`InvalidCredentials`, `EmailAlreadyInUse`, `UserDisabled`, `TooManyRequests`, `NetworkUnavailable`, `FirebaseNotConfigured`, `RequiresRecentLogin`, `Unknown`).
- **PendingChangesSummary / OwnerScope**: Reused from Feature `002` (`ObservePendingChangesUseCase`, `OwnerScope.DeviceLocal`, `OwnerScope.Account(accountId)`).

## Success Criteria

### Measurable Outcomes

- **SC-001**: Automated tests verify registration, sign-in, `"Forgot password?"` reset (success + validation/network/service errors), session restore, session expiration, and offline sign-out with `pendingCount == 0` and `pendingCount > 0` confirmation warning.
- **SC-002**: Automated cross-account integration tests (`Account A -> Sign out -> DeviceLocal -> Account B -> Sign out -> Account A`) prove 0 leaked tasks, 0 leaked tombstones, 0 leaked outbox records, and 100% retention of Account A's offline data across logout and re-login.
- **SC-003**: Automated tests verify zero crashes and deterministic `AuthError.FirebaseNotConfigured` handling when `FirebaseApp` / `google-services.json` is unconfigured.
- **SC-004**: Full Gradle quality gates (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`), Clean Architecture boundary check (0 Firebase types in `domain`/`presentation`), and emulator `connectedDebugAndroidTest` + live walkthrough pass 100%.

## Assumptions

- Feature `002`'s isolated partition contract (`OwnerScope.DeviceLocal` and `OwnerScope.Account(id)`) remains unchanged and is wired dynamically via `SessionOwnerScopeProvider`.
- Navigation 3 keeps `AccountKey` (renamed cleanly or replacing `AccountPlaceholderKey` while removing `AccountPlaceholderScreen`) inside `NavigationKeys.kt` and `MainNavigation.kt` without introducing any login gate at launch.
- Firebase BoM `35.3.0` (`com.google.firebase:firebase-bom:35.3.0` + `com.google.firebase:firebase-auth`) is approved; `com.google.gms.google-services` Gradle plugin is NOT applied until the developer supplies `app/google-services.json` so Gradle builds/tests cleanly out-of-the-box without requiring a dummy `google-services.json` file (and `google-services.json` should stay in `.gitignore` per `AGENTS.md` §10).

## Dependencies

- Depends on Features `001`–`005` (`OwnerScope`, `ObservePendingChangesUseCase`, Cobalt-Blue Material 3 design system).
- Unblocks Features `007` (Firebase remote data) and `008` (Offline synchronization engine).

## Explicit Exclusions

- Google Sign-In, Credential Manager, or other OAuth/federated providers.
- Account deletion (deferred until remote sync/deletion lifecycle in Features `007`–`008`).
- Team, role, or shared-workspace accounts.
- Silent anonymous-task migration or automatic transfer from `DeviceLocal` to an account.
