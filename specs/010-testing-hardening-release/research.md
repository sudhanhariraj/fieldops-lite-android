# Research & Hardening Findings: Feature 010 — Testing, Hardening, and Release Preparation

## Codebase & Release Inspection Findings

1. **Missing `app/proguard-rules.pro` File (`FR-003`, `FR-008`)**
   - **Finding**: `app/build.gradle.kts` (`buildTypes.release`) configures `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`, but `app/proguard-rules.pro` did not exist on disk.
   - **Decision**: Add `app/proguard-rules.pro` containing clean documentation and zero broad package-wide keep rules (`r8-analyzer` best practice; Navigation 3 `@Serializable` `NavKey`, Room, Hilt, and Firebase libraries supply consumer keep rules), and verify `.\gradlew.bat assembleRelease` passes cleanly. Keep `isMinifyEnabled = false` accurately documented as a known release-config item.

2. **Cloud Auto Backup / Device-Transfer Database Exclusion (`FR-003`, `FR-008`)**
   - **Finding**: `AndroidManifest.xml` specifies `android:allowBackup="true"` referencing `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`, both of which still contained untouched Android Studio `<!-- TODO -->` comments.
   - **Decision**: Configure both `backup_rules.xml` and `data_extraction_rules.xml` to explicitly exclude `database` (`fieldops_lite.db`) from cloud Auto Backup and device-to-device transfer so isolated account partitions, pending outbox `operationId`s, and `task_conflicts` snapshots never replay or leak across device restores.

3. **Singular/Plural Grammar & Duplicated `LOCAL_ONLY` Copy (`FR-009`)**
   - **Finding**: During Features `008`–`009` visual verification, `SyncStatusScreen`, `SettingsScreen`, and `DashboardScreen` rendered pluralized copy even for `1` item (`"1 pending changes"`, `"1 task conflicts detected"`, `"1 conflicts"`), and `SyncStatusScreen` showed `sync_status_local_only_message` in both the top banner and the card body.
   - **Decision**: Convert all 5 strings to proper `<plurals>` (`pluralStringResource`) in `strings.xml` + screens + tests (`SyncStatusScreenTest`, `SettingsScreenTest`, `DashboardScreenTest`), and give `SyncStatusScreen`'s card summary a distinct concise `LOCAL_ONLY` line (`sync_status_local_only_summary`).

4. **End-to-End Cross-Feature Sync + Conflict Lifecycle Integration Test (`FR-001`, `FR-002`)**
   - **Finding**: While individual layers (`OutboxReconciler`, `RoomSyncLocalStore`, `TaskSyncEngine`, `OfflineSyncRepository`, `OfflineConflictResolutionRepository`) are well tested in isolation, adding a combined multi-step lifecycle test (`SyncConflictLifecycleIntegrationTest`) proves the complete offline -> push fail -> edit/delete coalescing -> conflict detection -> `SaveAsNewTask` / `KeepLocal` -> re-sync -> account switch journey together.
