# Quickstart & Verification Guide: Feature 009 — Conflict Resolution and Reliability

## Run Automated Verification

```powershell
.\gradlew.bat spotlessApply
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug spotlessCheck
.\gradlew.bat connectedDebugAndroidTest
```

## Verify Specific Flows Locally

1. **Conflict Inspection & Active Two-Way Resolution (`FR-001`–`FR-003`, `FR-006`)**
   - Open `Settings -> Sync Status -> Conflicted tasks` or a conflicted task's `Task Details` banner (`Resolve conflict`).
   - Verify all 5 fields (`title`, `description`, `priority`, `status`, `dueDate`) plus revisions/timestamps appear with changed fields highlighted.
   - Exercise `Keep local`, `Accept remote`, and `Manual resolve` while offline; confirm `SyncStatus` updates immediately without requiring network.
2. **Remote Deletion Tombstone Conflict (`FR-004`)**
   - Open a conflict where remote has `deletedAt != null`.
   - Confirm only `Accept deletion` and `Save as new task` actions are available.
   - Choose `Save as new task`; verify original ID stays hidden/tombstoned and a new task with a fresh ID and `CREATE` outbox operation appears.
3. **Cancel / Back Without Resolving (`FR-005`, `US4`)**
   - Navigate Back from `ConflictResolutionScreen`; verify the conflict stays unresolved.
