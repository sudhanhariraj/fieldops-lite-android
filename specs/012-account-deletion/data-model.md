# Research & Data Model: Feature 012 — Account Deletion

## Ordered Deletion Sequence (Crash & Retry Safe)

1. Validate non-blank password (`AuthValidator.validatePasswordInput`) -> `AuthError.BlankPassword`.
2. Re-authenticate upfront (`AuthRepository.reauthenticateWithPassword(password)`):
   - Uses `EmailAuthProvider.getCredential(user.email, password)` -> `user.reauthenticate(credential).await()`.
   - Wrong password fails immediately with `AuthError.InvalidCredentials` (zero data modified).
   - Missing config fails immediately with `AuthError.FirebaseNotConfigured`.
3. Cancel background & active sync (`SyncRepository.cancelAndClearAccountData` split cleanly into `cancelAccountSync(ownerScope)` + `clearAccountPartition(ownerScope)`):
   - Prevents WorkManager or `TaskSyncEngine` from writing stale updates while deleting remote docs.
4. Erase remote Firestore data (`TaskRemoteRepository.deleteAllUserData(ownerId)`):
   - Creates/updates `/users/{ownerId}` `{ ownerId: ownerId, accountDeletionPending: true, requestedAt: FieldValue.serverTimestamp() }`.
   - Loops fetching `limit(200)` docs from `/users/{ownerId}/tasks` and deleting in batches via `firestore.batch()` until empty.
   - Deletes `/users/{ownerId}` marker document.
   - If network drops here, failure returns `NetworkUnavailable` without deleting auth user or purging local partition so user can retry cleanly.
5. Delete Firebase Auth identity (`AuthRepository.deleteCurrentUser()`):
   - Calls `user.delete().await()`, clears `expiredEmailState`, returning `AuthSession.Unauthenticated`.
6. Clear deleted account local partition (`SyncRepository.clearAccountPartition(OwnerScope.Account(accountId))`):
   - Single Room `withTransaction` deleting rows `WHERE owner_key = :ownerKey` from `tasks`, `pending_changes`, `sync_metadata`, and `task_conflicts`.
   - `device_local` and any other `account_*` partitions remain 100% untouched (verified on Room schema v2 without any DB schema bump!).
