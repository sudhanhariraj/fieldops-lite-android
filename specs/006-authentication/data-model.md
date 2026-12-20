# Data Model & Contracts: Feature 006 — Authentication and Account Management

> Zero Room schema changes (`FieldOpsDatabase` v1 and existing `Task` / `PendingChange` / `SyncMetadata` tables remain unchanged; owner isolation already keys every table on `ownerId` via `OwnerScope`).

## Domain Models (`feature/auth/domain/model/`)

### `AccountIdentity`
- `userId: String` (non-blank trimmed Firebase UID / account ID)
- `email: String` (normalized trimmed email address)
- `displayName: String? = null` (optional trimmed display name)

### `AuthSession` (`sealed interface`)
- `data object Loading : AuthSession`
- `data object Unauthenticated : AuthSession`
- `data class Authenticated(val account: AccountIdentity) : AuthSession`
- `data class SessionExpired(val email: String? = null) : AuthSession`

### `AuthError` (`sealed interface`)
- **Validation**:
  - `data object BlankEmail : AuthError`
  - `data object InvalidEmail : AuthError`
  - `data object BlankPassword : AuthError`
  - `data class WeakPassword(val minLength: Int) : AuthError` (`minLength = 6`)
  - `data object PasswordsDoNotMatch : AuthError`
- **Service / Session / Configuration**:
  - `data object InvalidCredentials : AuthError`
  - `data object EmailAlreadyInUse : AuthError`
  - `data object AccountNotFound : AuthError`
  - `data object UserDisabled : AuthError`
  - `data object TooManyRequests : AuthError`
  - `data object NetworkUnavailable : AuthError`
  - `data object FirebaseNotConfigured : AuthError`
  - `data object RequiresRecentLogin : AuthError`
  - `data object Unknown : AuthError`

## Validation Rules (`AuthValidator` in `feature/auth/domain/validation/`)
- `validateEmail(rawEmail: String)`: trims whitespace; blank -> `AuthError.BlankEmail`; non-matching pure-Kotlin email regex -> `AuthError.InvalidEmail`.
- `validateSignIn(email: String, password: String)`: checks `validateEmail(email)`, then blank password (`password.isBlank()`) -> `AuthError.BlankPassword`. (Preserves password untouched except blank check — never trims user passwords silently).
- `validateRegistration(email: String, password: String, confirmPassword: String)`: checks `validateEmail(email)`, blank password -> `AuthError.BlankPassword`, `password.length < 6` -> `AuthError.WeakPassword(6)`, `password != confirmPassword` -> `AuthError.PasswordsDoNotMatch`.
- `validateAccountIdentity(userId: String, email: String)`: rejects blank UID or invalid email cleanly before exposing `Authenticated`.

## Repository & Data Source Contracts

### `AuthRepository` (`feature/auth/domain/repository/`)
- `val isFirebaseConfigured: Boolean`
- `fun observeSession(): Flow<AuthSession>`
- `fun currentSession(): AuthSession`
- `suspend fun signInWithEmail(email: String, password: String): AppOutcome<AccountIdentity, AuthError>`
- `suspend fun registerWithEmail(email: String, password: String): AppOutcome<AccountIdentity, AuthError>`
- `suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError>`
- `suspend fun signOut(): AppOutcome<Unit, AuthError>`
- `suspend fun refreshSession(): AppOutcome<AuthSession, AuthError>`

### `OwnerScopeProvider` Integration (`SessionOwnerScopeProvider` in `feature/auth/data/`)
- Maps `AuthSession`:
  - `AuthSession.Authenticated(account)` -> `OwnerScope.Account(account.userId)`
  - `AuthSession.Loading`, `AuthSession.Unauthenticated`, `AuthSession.SessionExpired` -> `OwnerScope.DeviceLocal`

## Presentation Contracts

### `AccountScreen` (`feature/auth/presentation/`)
- `AccountAuthMode` (`enum`): `SIGN_IN`, `REGISTER`
- `AccountUiState`:
  - `isLoading: Boolean = true`
  - `isFirebaseConfigured: Boolean = false`
  - `session: AuthSession = AuthSession.Loading`
  - `authMode: AccountAuthMode = AccountAuthMode.SIGN_IN`
  - `email: String = ""`
  - `password: String = ""`
  - `confirmPassword: String = ""`
  - `isPasswordVisible: Boolean = false`
  - `emailError: UiText? = null`
  - `passwordError: UiText? = null`
  - `confirmPasswordError: UiText? = null`
  - `generalError: UiText? = null`
  - `statusMessage: UiText? = null`
  - `isSubmitting: Boolean = false`
  - `pendingChangeCount: Int = 0`
  - `showPendingSignOutDialog: Boolean = false`
  - `showResetPasswordDialog: Boolean = false`
  - `resetEmail: String = ""`
  - `resetEmailError: UiText? = null`
  - `resetError: UiText? = null`
  - `isSendingReset: Boolean = false`
- `AccountUiEvent` (`sealed interface`):
  - `NavigateBackClicked`, `RetrySessionCheck`, `SelectAuthMode(mode)`
  - `EmailChanged(email)`, `PasswordChanged(password)`, `ConfirmPasswordChanged(confirmPassword)`, `TogglePasswordVisibility`
  - `SubmitAuthClicked`
  - `RequestResetPassword`, `ResetEmailChanged(email)`, `DismissResetPassword`, `ConfirmSendPasswordReset`
  - `RequestSignOut`, `DismissSignOutDialog`, `ConfirmSignOut`
  - `DismissStatusMessage`
- `AccountEffect` (`sealed interface`): `NavigateBack`

### `SettingsContract` Update (`feature/settings/presentation/`)
- `AccountStatusUi`:
  - `SIGNED_OUT_LOCAL` (not unconfigured placeholder — functional Sign-in entry)
  - `SIGNED_IN(email: String)`
  - `SESSION_EXPIRED(email: String?)`
  - `UNCONFIGURED` (Firebase not configured, still navigates to Account screen)
- Replace `accountPlaceholderAvailable` / `OpenAccountPlaceholder` / `NavigateToAccountPlaceholder` cleanly with `accountStatus: AccountStatusUi` / `OpenAccount` / `NavigateToAccount`.
