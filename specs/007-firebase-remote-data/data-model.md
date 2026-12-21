# Data Model & Contracts: Feature 007 — Firebase Remote Data

> Zero Room schema changes (`FieldOpsDatabase` v1 remains unchanged). Feature `007` adds pure-Kotlin remote domain contracts in `feature/task/domain/` and Firestore DTOs, mappers, data source, repository, and security rules in `feature/task/data/` + repo root.

---

## 1. Domain Models (`feature/task/domain/model/`, Pure Kotlin)

### `RemoteTaskRecord`
Owner-scoped representation of a committed remote task (`FR-001`, `FR-003`):
- `task: Task` (`ownerScope` is strictly `OwnerScope.Account`, `revision >= 1L`, `deletedAt != null` for remote tombstones)
- `serverUpdatedAt: Instant` (server-assigned UTC change timestamp)
- `lastOperationId: String` (non-blank idempotency key of the latest accepted remote mutation)

### `RemoteTaskCursor`
Pure-Kotlin value object wrapping an opaque `String` cursor compatible with `SyncMetadata.remoteCursor` (`FR-013`):
- `value: String` (non-blank opaque token encoding `(serverUpdatedAtEpochSeconds, serverUpdatedAtNanos, taskId)`)

### `RemoteChangePage`
Paginated incremental change-feed response (`FR-002`, `FR-012`, `FR-013`):
- `records: List<RemoteTaskRecord>` (ordered deterministically by `(serverUpdatedAt ASC, taskId ASC)`)
- `nextCursor: RemoteTaskCursor?` (`null` if page is empty or no further cursor advance; otherwise points to the last record in `records`)
- `hasMore: Boolean`
- `requiresFullResync: Boolean = false` (set when a cursor is older than an optional server-side retention horizon)

### `RemoteSnapshotPage`
Paginated full-snapshot response used by the Deletion-Recovery Strategy (`FR-012`):
- `records: List<RemoteTaskRecord>` (ordered deterministically by `taskId ASC`)
- `nextPageToken: String?`
- `hasMore: Boolean`

### `RemoteCreateTaskRequest`, `RemoteUpdateTaskRequest`, `RemoteDeleteTaskRequest`
- `RemoteCreateTaskRequest`:
  - `ownerId: String` (non-blank account UID)
  - `taskId: String`
  - `operationId: String`
  - `draft: TaskDraft`
  - `clientCreatedAt: Instant`
  - `clientUpdatedAt: Instant`
- `RemoteUpdateTaskRequest`:
  - `ownerId: String`
  - `taskId: String`
  - `operationId: String`
  - `expectedRevision: Long` (`>= 1L`)
  - `draft: TaskDraft`
  - `clientUpdatedAt: Instant`
- `RemoteDeleteTaskRequest`:
  - `ownerId: String`
  - `taskId: String`
  - `operationId: String`
  - `expectedRevision: Long` (`>= 1L`)
  - `deletedAt: Instant`

### `RemoteMutationOutcome` (`sealed interface`)
- `data class Committed(val record: RemoteTaskRecord) : RemoteMutationOutcome`
- `data class Conflict(val remoteRecord: RemoteTaskRecord) : RemoteMutationOutcome`

### `RemoteTaskError` (`sealed interface`)
Pure-Kotlin error hierarchy (`FR-009`, `FR-011`, never exposes Firebase/Firestore exceptions):
- `data object FirebaseNotConfigured : RemoteTaskError`
- `data object Unauthenticated : RemoteTaskError`
- `data object PermissionDenied : RemoteTaskError`
- `data class NotFound(val taskId: String) : RemoteTaskError`
- `data class ValidationFailed(val reason: String) : RemoteTaskError`
- `data object InvalidCursor : RemoteTaskError`
- `data object CursorStale : RemoteTaskError`
- `data class InvalidRemoteData(val taskId: String?) : RemoteTaskError`
- `data object NetworkUnavailable : RemoteTaskError`
- `data object Unavailable : RemoteTaskError`
- `data object RateLimited : RemoteTaskError`
- `data object Unknown : RemoteTaskError`

---

## 2. Repository & Data Source Contracts

### `TaskRemoteRepository` (`feature/task/domain/repository/`)
- `val isConfigured: Boolean`
- `suspend fun createTask(request: RemoteCreateTaskRequest): AppOutcome<RemoteMutationOutcome, RemoteTaskError>`
- `suspend fun getTask(ownerId: String, taskId: String): AppOutcome<RemoteTaskRecord?, RemoteTaskError>`
- `suspend fun updateTask(request: RemoteUpdateTaskRequest): AppOutcome<RemoteMutationOutcome, RemoteTaskError>`
- `suspend fun deleteTask(request: RemoteDeleteTaskRequest): AppOutcome<RemoteMutationOutcome, RemoteTaskError>`
- `suspend fun fetchChanges(ownerId: String, cursor: RemoteTaskCursor?, pageSize: Int = DEFAULT_PAGE_SIZE, retentionHorizonDays: Int? = null): AppOutcome<RemoteChangePage, RemoteTaskError>`
- `suspend fun fetchAllTasks(ownerId: String, pageToken: String? = null, pageSize: Int = DEFAULT_PAGE_SIZE): AppOutcome<RemoteSnapshotPage, RemoteTaskError>`

*(Also exposes pure-Kotlin `RemoteCursorCodec` / validation helpers in domain or data so cursor encoding/decoding and request validation are unit-tested without Android.)*

### `TaskRemoteDataSource` (`feature/task/data/remote/`)
Data-layer interface implemented by `FirestoreTaskRemoteDataSource` and faked cleanly in tests.

---

## 3. Firestore Document Schema (`users/{userId}/tasks/{taskId}`)

| Field | Firestore Type | Constraints & Security Rules (`firestore.rules`) |
|---|---|---|
| `id` | `string` | Required, `== taskId`, immutable on update |
| `ownerId` | `string` | Required, `== userId`, immutable on update |
| `title` | `string` | Required, trimmed, `1..120` Unicode characters |
| `description` | `string` | Required, `0..2000` Unicode characters |
| `priority` | `string` | Required, in `['LOW', 'MEDIUM', 'HIGH']` |
| `status` | `string` | Required, in `['TODO', 'IN_PROGRESS', 'COMPLETED']` |
| `dueDate` | `string \| null` | `null` or ISO-8601 `YYYY-MM-DD` (`^\d{4}-\d{2}-\d{2}$`) |
| `createdAt` | `timestamp` | Required, immutable on update |
| `updatedAt` | `timestamp` | Required (`>= createdAt` logically) |
| `deletedAt` | `timestamp \| null` | `null` when active; non-null UTC timestamp for tombstones |
| `revision` | `int` (`Long`) | Required; `== 1` on create, `== resource.data.revision + 1` on update |
| `serverUpdatedAt` | `timestamp` | Required; `== request.time` (server-assigned via `FieldValue.serverTimestamp()`) |
| `lastOperationId` | `string` | Required, `1..128` characters |

- **Hard deletes**: `allow delete: if false;` (clients may NEVER hard-delete documents).
- **Exact key whitelist**: `keys().hasOnly(...)` and `keys().hasAll(...)` prevent arbitrary extra fields.

---

## 4. Deletion-Recovery Strategy (Addressing >30-Day Offline Intervals)

1. **Default Mode (Permanent Tombstones)**: `retentionHorizonDays = null` (and no server TTL configured). Remote tombstones (`deletedAt != null`) remain in `users/{userId}/tasks/{taskId}` indefinitely so a device offline for 90+ days resumes from its `RemoteTaskCursor` and receives every tombstone in `(serverUpdatedAt, id)` order with zero resurrection risk.
2. **Optional Server-Side TTL Mode (`>= 30` days)**: If an operator configures Firestore TTL on `tombstoneExpireAt` (`>= 30` days) later:
   - `fetchChanges(..., retentionHorizonDays)` checks whether `cursor.serverUpdatedAt` precedes `now - retentionHorizonDays`.
   - When the cursor falls behind the retention window, `fetchChanges` does **not** return a misleading empty/partial delta; instead it signals `requiresFullResync = true` (or `RemoteTaskError.CursorStale` when configured strictly), directing Feature `008` to call `fetchAllTasks(ownerId, pageToken, pageSize)` to reconcile the authoritative remote snapshot and mark missing previously-synced local tasks as deleted without resurrecting them.
