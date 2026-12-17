# Quickstart & Validation Guide: Domain and Local Persistence (Feature 002)

**Feature**: `002-domain-local-persistence` | **Date**: 2026-12-17

This guide documents how to validate Feature 002 end-to-end once implemented. Feature 002 contains no UI screens (UI arrives in Feature 003), so validation is performed via local JUnit 5 tests, instrumented Room SQLite tests, lint, and formatting gates.

---

## Prerequisites

1. Approved dependencies (`androidx.room` `2.8.5`) added to `gradle/libs.versions.toml` and `app/build.gradle.kts`.
2. Exported Room schema location configured at `app/schemas`.
3. Available Android SDK / emulator (for `connectedDebugAndroidTest` Room persistence & restart tests).

---

## Verification Commands

Run all configured quality gates from repository root (`Windows PowerShell`):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
```

Run instrumented Room persistence, transaction atomicity, tombstone, and restart-reopen tests (requires connected emulator/device):

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

---

## Validation Scenarios & Expected Outcomes

1. **US1 — Offline Durable Task Lifecycle (`FR-001`–`FR-004`, `FR-007`–`FR-010`, `SC-001`–`SC-003`)**
   - Create, edit, change status, and delete tasks via domain use cases with no network.
   - Verify active observers emit updates immediately.
   - Close and reopen a file-backed `FieldOpsDatabase` in instrumented tests and confirm tasks, tombstones (`deletedAt`), coalesced `pending_changes`, and `sync_metadata` survive restart.
   - Verify simulated transaction failures roll back both task and outbox writes atomically.

2. **US2 — Reactive Observation, Search, Filter & Deterministic Sort (`FR-006`, `SC-005`)**
   - Seed tasks with mixed case titles/descriptions, all statuses/priorities, equal sort values, and `null` due dates.
   - Verify search matches title/description case-insensitively, filters combine accurately, missing due dates always appear last, and ties break deterministically.
   - Verify `LocalDate` due dates stay invariant across timezone/DST offsets while `createdAt`/`updatedAt`/`deletedAt` remain UTC `Instant`s (`FR-018`).

3. **US3 — Domain-Layer Input Validation & Error Mapping (`FR-005`, `FR-011`, `SC-004`)**
   - Submit blank/whitespace titles, titles > 120 Unicode code points, descriptions > 2,000 Unicode code points, invalid raw priority/status/dueDate strings, and invalid owner scopes directly to domain use cases.
   - Verify `AppOutcome.Failure(TaskError.Validation.*)` is returned and previously persisted tasks remain unchanged.
   - Trigger storage failures at the data source boundary and verify `AppOutcome.Failure(TaskError.StorageFailure)` is returned without leaking `SQLiteException`.

4. **US4 — Partition Isolation & Safe Retention (`FR-012`–`FR-017`, `SC-006`)**
   - Create, edit, and delete tasks in `OwnerScope.DeviceLocal` and assert `pending_changes` remains completely empty (`0` rows).
   - Switch active owner from `DeviceLocal` to `OwnerScope.Account("user-a")`; verify `DeviceLocal` tasks remain intact in `DeviceLocal` and do not appear in Account A's task results or outbox.
   - Seed Account A and Account B tasks + outbox rows; switch to Account B and back to `DeviceLocal` (simulating logout); assert zero cross-account visibility and zero deletion/reassignment of Account A's tasks or pending changes.
