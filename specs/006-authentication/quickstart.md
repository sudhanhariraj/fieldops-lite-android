# Quickstart Validation Guide: Feature 006 — Authentication & Account Management

## 1. Local Build, Unit Tests, Lint & Format Gates (Zero `google-services.json` Required)

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
```

## 2. Specific Verification Scenarios Required Before Sign-Off

1. **Missing Firebase Configuration (`app/google-services.json` absent)**:
   - Launch app on emulator; verify no startup crash and app starts directly in `DeviceLocal` Dashboard/Tasks (no login gate).
   - Open `Settings` -> tap `Account` -> verify clean unconfigured notice + disabled/safe error (`Firebase authentication is not configured`) without leaking exceptions.
2. **Account Isolation Across Sign-Out & Account Switch (Unit + Instrumented Integration Tests)**:
   - Seed `DeviceLocal` task `d-1`, sign in Account A and seed task `a-1` + outbox op, sign out Account A offline -> verify `DeviceLocal` only sees `d-1` (no `a-1` or outbox).
   - Sign in Account B -> verify Account B sees zero tasks/outbox from `a-1` or `d-1`.
   - Sign out Account B and sign back in Account A -> verify Account A's `a-1` and pending outbox op remain completely intact.
3. **Offline Logout With Pending Changes Warning**:
   - With `OwnerScope.Account("user-a")` active and `pendingChangeCount == 2`, trigger `RequestSignOut` offline -> verify confirmation warning displays `"2"` unsynchronized pending changes, cancel keeps session active, confirm signs out offline cleanly while retaining Account A's Room records.
4. **Password-Reset Validation & Firebase Error Mapping**:
   - Verify blank/invalid email rejected cleanly client-side; verify Firebase `InvalidEmail`, `AccountNotFound`/`InvalidCredentials`, `TooManyRequests`, `NetworkUnavailable`, and `FirebaseNotConfigured` map to safe strings with zero Firebase exception leakage.
5. **Emulator End-to-End Tests**:
   - Run `.\gradlew.bat clean connectedDebugAndroidTest --no-build-cache` and walk through Settings -> Account (`Sign in`, `Register`, `Forgot password?`, `Unavailable`/`Unconfigured` state, back navigation) and existing Task CRUD flows.
