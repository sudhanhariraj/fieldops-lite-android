# Data Model: Domain and Local Persistence (Feature 002)

**Feature**: `002-domain-local-persistence` | **Date**: 2026-12-17

This document is the canonical definition of all domain models, constraints, validation rules, error types, and Room persistence tables for Feature 002.

---

## 1. Domain Models (`feature/task/domain/model/`, Pure Kotlin)

### `OwnerScope`
Partition boundary isolating anonymous device-local data from authenticated account data.

| Variant | Field(s) | Constraints | Behavior |
|---|---|---|---|
| `OwnerScope.DeviceLocal` | *(object)* | Singleton partition | Pre-sign-in / anonymous local-only tasks. **Never** generates `PendingChange` outbox entries. Never auto-transferred on sign-in. |
| `OwnerScope.Account` | `accountId: String` | `accountId.trim().isNotEmpty()`, no control characters | Authenticated user partition. Mutations record atomic `PendingChange` outbox entries. Isolated per `accountId`. |

### `TaskPriority`
Enum values (`FR-002`, ordered lowest to highest rank):
- `LOW` (rank 1)
- `MEDIUM` (rank 2)
- `HIGH` (rank 3)

### `TaskStatus`
Enum values (`FR-003`):
- `TODO`
- `IN_PROGRESS`
- `COMPLETED`

### `Task`
Canonical immutable domain entity (`FR-001`, `FR-018`):

| Field | Type | Required / Nullable | Constraints & Semantics |
|---|---|---|---|
| `Task.id` | `String` | Required | Non-blank stable identifier (UUID string generated on creation). |
| `Task.ownerScope` | `OwnerScope` | Required | Explicit partition (`DeviceLocal` or `Account(accountId)`). |
| `Task.title` | `String` | Required | Trimmed leading/trailing whitespace; non-blank; `1..120` Unicode code points (`FR-005`). |
| `Task.description` | `String` | Required (empty allowed) | Trimmed leading/trailing whitespace; `0..2000` Unicode code points (`FR-005`). Defaults to `""`. |
| `Task.priority` | `TaskPriority` | Required | One of `LOW`, `MEDIUM`, `HIGH` (`FR-002`). |
| `Task.status` | `TaskStatus` | Required | One of `TODO`, `IN_PROGRESS`, `COMPLETED` (`FR-003`). |
| `Task.dueDate` | `LocalDate?` | Optional | `java.time.LocalDate` calendar date (`YYYY-MM-DD`), **no timezone or time-of-day conversion** (`FR-018`). `null` means no due date. |
| `Task.createdAt` | `Instant` | Required | `java.time.Instant` UTC instant assigned at creation (`FR-018`). Immutable after creation. |
| `Task.updatedAt` | `Instant` | Required | `java.time.Instant` UTC instant assigned at creation and updated on every mutation (`FR-018`). `updatedAt >= createdAt`. |
| `Task.deletedAt` | `Instant?` | Optional | `java.time.Instant?` UTC instant tombstone set on deletion; `null` for active tasks (`FR-008`, `FR-018`). |
| `Task.revision` | `Long` | Required | Non-negative integer (`>= 0L`). Initial local creation revision is `0L` (`FR-001`, `FR-005`). |

### `TaskDraft` & `TaskRawInput` (Validation Inputs)
- `TaskDraft`: Typed creation/update payload (`title: String`, `description: String = ""`, `priority: TaskPriority`, `status: TaskStatus`, `dueDate: LocalDate? = null`).
- `TaskRawInput`: Boundary input for unvalidated external/raw string inputs (`title: String`, `description: String = ""`, `priority: String`, `status: String`, `dueDate: String? = null`) parsed & validated in the domain layer (`TaskValidator`) so invalid status, priority, or ISO-8601 date strings fail cleanly with `TaskError.Validation` (`FR-005`, US3 Scenario 2).

### `TaskQuery`, `TaskSortOption`, `SortDirection` (`FR-006`)
- `TaskSortOption`: `CREATED_AT`, `DUE_DATE`, `PRIORITY`
- `SortDirection`: `ASCENDING`, `DESCENDING`
- `TaskQuery`:
  - `TaskQuery.searchQuery: String = ""` (trimmed; empty matches all; non-empty matches case-insensitive substring in `title` OR `description`)
  - `TaskQuery.statuses: Set<TaskStatus> = emptySet()` (empty = all statuses)
  - `TaskQuery.priorities: Set<TaskPriority> = emptySet()` (empty = all priorities)
  - `TaskQuery.sortBy: TaskSortOption = TaskSortOption.CREATED_AT`
  - `TaskQuery.sortDirection: SortDirection? = null` (`null` resolves to the field's default direction):
    - `CREATED_AT` default `DESCENDING`: `createdAt DESC`, tie-breakers `updatedAt DESC`, `id ASC`. (With `ASCENDING`: `createdAt ASC`, `updatedAt ASC`, `id ASC`.)
    - `DUE_DATE` default `ASCENDING`: non-null `dueDate` ascending (`ASCENDING`) or descending (`DESCENDING`), **`null` due dates ALWAYS placed last**, tie-breakers `priority` (`HIGH > MEDIUM > LOW`), `createdAt DESC`, `id ASC`.
    - `PRIORITY` default `DESCENDING`: `priority` rank (`HIGH > MEDIUM > LOW` for `DESCENDING`, `LOW > MEDIUM > HIGH` for `ASCENDING`), tie-breakers `dueDate ASC` (`null` last), `createdAt DESC`, `id ASC`.

### `PendingChange`, `PendingOperationType`, `PendingChangeStatus` (`FR-009`, `FR-010`, `FR-014`)
Only created and stored for `OwnerScope.Account`; **never** created for `OwnerScope.DeviceLocal`.

- `PendingOperationType`: `CREATE`, `UPDATE`, `DELETE`
- `PendingChangeStatus`: `PENDING`, `IN_FLIGHT`, `FAILED`

| Field | Type | Required / Nullable | Constraints & Semantics |
|---|---|---|---|
| `PendingChange.operationId` | `String` | Required | Non-blank stable UUID for idempotency. |
| `PendingChange.ownerScope` | `OwnerScope.Account` | Required | Must be an authenticated account partition; never `DeviceLocal`. |
| `PendingChange.taskId` | `String` | Required | Non-blank target `Task.id`. |
| `PendingChange.operationType` | `PendingOperationType` | Required | `CREATE`, `UPDATE`, or `DELETE`. |
| `PendingChange.baseRevision` | `Long` | Required | Non-negative revision (`>= 0L`) on which the mutation is based. |
| `PendingChange.sequenceNumber` | `Long` | Required | Strictly positive monotonically increasing number (`>= 1L`) preserving deterministic ordering. |
| `PendingChange.title` | `String?` | Conditional | Non-null for `CREATE` and `UPDATE`. |
| `PendingChange.description` | `String?` | Conditional | Non-null for `CREATE` and `UPDATE`. |
| `PendingChange.priority` | `TaskPriority?` | Conditional | Non-null for `CREATE` and `UPDATE`. |
| `PendingChange.status` | `TaskStatus?` | Conditional | Non-null for `CREATE` and `UPDATE`. |
| `PendingChange.dueDate` | `LocalDate?` | Optional | Calendar date snapshot (`YYYY-MM-DD`). |
| `PendingChange.deletedAt` | `Instant?` | Conditional | Non-null UTC instant for `DELETE`. |
| `PendingChange.createdAt` | `Instant` | Required | UTC instant when outbox entry was first created. |
| `PendingChange.updatedAt` | `Instant` | Required | UTC instant of latest coalesced update. |
| `PendingChange.attemptCount` | `Int` | Required | Non-negative retry counter (`>= 0`), initialized to `0`. |
| `PendingChange.syncStatus` | `PendingChangeStatus` | Required | Initialized to `PENDING`. |

### `SyncMetadata` (`FR-012`, `FR-016`, `FR-017`)
Per-account synchronization progress state (`OwnerScope.Account` only).

| Field | Type | Required / Nullable | Constraints & Semantics |
|---|---|---|---|
| `SyncMetadata.ownerScope` | `OwnerScope.Account` | Required | Authenticated account partition. |
| `SyncMetadata.lastSuccessfulSyncAt` | `Instant?` | Optional | Last successful sync UTC instant (`null` before first sync). |
| `SyncMetadata.remoteCursor` | `String?` | Optional | Opaque remote feed cursor (`null` before first sync). |
| `SyncMetadata.updatedAt` | `Instant` | Required | UTC instant of last metadata write. |

### `TaskError` (`FR-005`, `FR-011`)
Pure-Kotlin sealed error hierarchy (never wraps or exposes `SQLiteException` or Room types):
- `TaskError.Validation` (sealed):
  - `BlankTitle`
  - `TitleTooLong(maxLength: Int = 120, actualLength: Int)`
  - `DescriptionTooLong(maxLength: Int = 2000, actualLength: Int)`
  - `InvalidPriority(rawValue: String)`
  - `InvalidStatus(rawValue: String)`
  - `InvalidDueDate(rawValue: String)`
  - `InvalidOwnerScope`
  - `InvalidTaskId`
  - `InvalidRevision(revision: Long)`
- `TaskError.NotFound(taskId: String)` (when updating, changing status of, or deleting a missing or already-deleted task)
- `TaskError.StorageFailure` (mapped from `SQLiteException` / persistence exceptions without leaking framework details)

---

## 2. State Transitions & Outbox Reconciliation Rules

### Task Lifecycle
1. **Active**: `deletedAt == null`. Visible in active task queries/observations.
2. **Deleted (Tombstone)**: `deletedAt != null`, `updatedAt == deletedAt`. Excluded from all active task queries/observations; retained locally so future sync cannot resurrect deleted items. Editing or re-deleting an already-deleted task returns `TaskError.NotFound`.

### Pending Outbox Reconciliation (Inside Atomic Transaction, `OwnerScope.Account` Only)
- If `ownerScope is OwnerScope.DeviceLocal`: **no rows are ever inserted, updated, or deleted in `pending_changes`** (`FR-014`).
- If `ownerScope is OwnerScope.Account`: inspect any existing `PENDING` row for `(ownerKey, taskId)`:
  1. **Create**: Inserts `CREATE` (`baseRevision = 0L`, new `operationId`, next `sequenceNumber`, `syncStatus = PENDING`).
  2. **Update / Status Change**:
     - Existing `PENDING CREATE` → update snapshot fields and `updatedAt` in place (keep `CREATE`, `operationId`, `baseRevision = 0L`, `sequenceNumber`).
     - Existing `PENDING UPDATE` → update snapshot fields and `updatedAt` in place (keep `UPDATE`, `operationId`, original `baseRevision`, `sequenceNumber`).
     - No `PENDING` row (synced task or prior op is `IN_FLIGHT`) → insert new `PENDING UPDATE` (`baseRevision = task.revision`, next `sequenceNumber`).
  3. **Delete**:
     - Existing `PENDING CREATE` → delete the unsent `PENDING CREATE` row (task was never synced remotely; local `deletedAt` tombstone remains).
     - Existing `PENDING UPDATE` → update row to `DELETE` (`deletedAt = now`, clear/keep null payload fields as needed, keep original `baseRevision` and `operationId`, update `updatedAt`).
     - No `PENDING` row (synced task or prior op is `IN_FLIGHT`) → insert `PENDING DELETE` (`baseRevision = task.revision`, `deletedAt = now`, next `sequenceNumber`).

---

## 3. Room Persistence Schema (`feature/task/data/local/`, Data Layer Only)

Database: `FieldOpsDatabase` (`version = 1`, `exportSchema = true`). Destructive fallback migrations are prohibited.

### Owner Key Mapping (`OwnerScopeMapper`)
- `OwnerScope.DeviceLocal` ↔ `"local:device"`
- `OwnerScope.Account(id)` ↔ `"account:${id.trim()}"`

### Table `tasks` (`TaskEntity`)
- Columns: `id` (PK), `owner_key`, `title`, `description`, `priority`, `status`, `due_date`, `created_at_epoch_ms`, `updated_at_epoch_ms`, `deleted_at_epoch_ms`, `revision`
- Indices: `index_tasks_owner_key_deleted_at_epoch_ms` on `("owner_key", "deleted_at_epoch_ms")`

### Table `pending_changes` (`PendingChangeEntity`)
- Columns: `operation_id` (PK), `owner_key`, `task_id`, `operation_type`, `base_revision`, `sequence_number`, `title`, `description`, `priority`, `status`, `due_date`, `deleted_at_epoch_ms`, `created_at_epoch_ms`, `updated_at_epoch_ms`, `attempt_count`, `sync_status`
- Indices:
  - `index_pending_changes_owner_key_sequence_number` on `("owner_key", "sequence_number")`
  - `index_pending_changes_owner_key_task_id_sync_status` on `("owner_key", "task_id", "sync_status")`

### Table `sync_metadata` (`SyncMetadataEntity`)
- Columns: `owner_key` (PK), `last_successful_sync_epoch_ms`, `remote_cursor`, `updated_at_epoch_ms`
