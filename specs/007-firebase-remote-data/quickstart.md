# Quickstart Validation Guide: Feature 007 — Firebase Remote Data

## 1. Local Build, Unit Tests, Lint & Format Gates (Zero `google-services.json`, Node, or Firebase CLI Required)

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
```

All JVM unit and contract tests covering:
- `RemoteTaskValidator` and `RemoteCursorCodec` (deterministic `(serverUpdatedAt, taskId)` pagination with same-timestamp ties),
- `FirestoreTaskRepository` & `TaskRemoteUseCases`,
- `RemoteTaskErrorMapper` & `RemoteTaskDtoMapper`,
- Atomic revision conflict detection, `operationId` idempotency, tombstone writes, permanent tombstone retention vs. `>30`-day stale-cursor full-snapshot deletion recovery (`InMemoryRemoteTaskStore` / fake data source),
- Missing Firebase configuration (`FirebaseNotConfigured`) safe fallback

run cleanly offline without secrets or Node.js.

## 2. Optional: Running Firestore Security Rules & Emulator Tests Locally

Prerequisites (optional, only needed to execute `tests/firestore-rules/` against the real Firestore Emulator):
1. Install Node.js (LTS, e.g., 20+) and Firebase CLI (`npm install -g firebase-tools`).
2. Install rule test dependencies:
   ```powershell
   cd tests\firestore-rules
   npm install
   ```
3. Run the emulator security-rules & revision/cursor test suite (no Firebase project credentials or `google-services.json` required—uses local emulator project ID `demo-fieldops-lite`):
   ```powershell
   firebase emulators:exec --only firestore "npm test"
   ```

## 3. Connecting a Real Firebase Project Locally (Do Not Commit Secrets)

1. In Firebase Console, enable **Cloud Firestore** (and **Email/Password** in Authentication from Feature `006`, plus **App Check** before production release).
2. Download your project's `google-services.json` into `app/google-services.json` (already gitignored).
3. Deploy rules and composite index from repo root:
   ```powershell
   firebase deploy --only firestore:rules,firestore:indexes
   ```
4. Never commit `app/google-services.json`, service-account JSON keys, or `.firebaserc` project secrets.
