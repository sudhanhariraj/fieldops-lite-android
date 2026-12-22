# Quickstart & Data Model: Feature 014 — App Check & Push-Triggered Sync

## Silent Push Data Message Contract

```json
{
  "data": {
    "type": "sync_tasks",
    "ownerId": "<firebase-uid>",
    "reason": "remote_task_change"
  }
}
```

- Missing `type != "sync_tasks"` or blank/mismatched `ownerId` -> ignored safely (`false`).
- Signed out or `SessionExpired` -> ignored safely (`false`).
- Active `AuthSession.Authenticated` with `userId == ownerId` -> schedules coordinated `WorkManager` background sync via `SyncRepository.scheduleBackgroundSyncIfNeeded()`.

## Firebase Console & Backend Setup (Optional)

1. In Firebase Console -> **App Check**, register Android app `com.harid.fieldopslite` with **Play Integrity** (using release SHA-256) and add local debug tokens printed in logcat when testing debug builds.
2. Deploy a Firestore trigger (e.g. Cloud Function `onDocumentWritten("users/{userId}/tasks/{taskId}")`) sending silent FCM data messages (`android.priority: "normal"`, no `notification` block) containing `{ "type": "sync_tasks", "ownerId": userId }` to topic/tokens registered by signed-in user devices.
3. On clean checkouts without `app/google-services.json`, `FieldOpsApplication` safely skips App Check initialization and runs offline local features + all Gradle/emulator checks without errors.
