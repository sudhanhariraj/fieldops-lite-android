# Feature Specification: Firebase App Check and Push-Triggered Sync

**Feature Branch**: `feature/014-appcheck-push-sync`
**Created**: 2026-12-22
**Status**: Clarified
**Input**: Add Firebase App Check attestation for remote backend protection and optional silent push-triggered background synchronization so multi-device changes converge promptly without foreground polling.

## Clarifications

### Session 2026-12-22

- Q: Should silent push notifications only enqueue background synchronization silently when a user is signed in, or also support user-facing notification preferences? -> A: Implement silent data-message background sync triggers (`POST_NOTIFICATIONS` not requested); no user-facing notification banners or sound alerts. Enqueue existing `WorkManager` coordinated sync strictly when an active `AuthSession.Authenticated` user matches the signal's target account ID, and ignore signals when signed out or mismatched (`FR-003`, `FR-004`).
- Q: Which App Check attestation providers should debug vs. release builds use? -> A: Use build-variant Hilt bindings so `debug` builds install `DebugAppCheckProviderFactory` (`debugImplementation`) and `release` builds install `PlayIntegrityAppCheckProviderFactory` (`implementation`), never shipping debug attestation dependencies inside release APKs. When `app/google-services.json` is absent (`FirebaseApp.getApps(context)` empty), skip App Check initialization safely so clean checkouts and CI run with zero secrets (`FR-001`, `FR-002`, `SC-001`).

## User Scenarios & Testing

### User Story 1 - Enforce backend attestation safely when configured (Priority: P1)

As a security maintainer, remote authentication and task-sync requests include valid app attestation tokens in configured environments so unauthorized scripts or cloned clients cannot abuse project quotas, while clean checkouts without secrets remain buildable and testable.

**Why this priority**: `AGENTS.md` §10 identifies App Check as an essential production security control alongside Security Rules.

**Independent Test**: Verify initialization attaches the configured App Check provider when Firebase is configured, skips safely when `app/google-services.json` is absent (`FirebaseNotConfigured`), and keeps unit/emulator tests passing without secrets.

**Acceptance Scenarios**:

1. **Given** a configured release or debug build with `google-services.json`, **When** initializing Firebase services, **Then** the appropriate App Check provider is installed without exposing secrets in Git.
2. **Given** an unconfigured clean checkout without `google-services.json`, **When** building, running unit tests, or launching the app, **Then** startup succeeds safely with zero crashes or missing-config errors.

---

### User Story 2 - Trigger prompt background sync on remote change notifications (Priority: P2)

As a multi-device user, when I update a task on one device, another signed-in device receives a silent signal to schedule background sync promptly rather than waiting for periodic or manual sync.

**Why this priority**: Improves multi-device freshness while preserving offline-first guarantees, single-flight sync coordination, and explicit conflict handling from Features `008` and `009`.

**Independent Test**: Simulate incoming remote change signal while signed in vs. signed out; verify signed-in sessions enqueue coordinated single-flight background sync while signed-out sessions ignore remote wakeups safely.

**Acceptance Scenarios**:

1. **Given** an authenticated user receives a remote-change push signal, **When** handling the signal, **Then** existing WorkManager/single-flight sync runs cleanly without duplicating manual or periodic sync work or bypassing conflict detection.
2. **Given** the device is signed out (`OwnerScope.DeviceLocal`) or notifications belong to another account, **When** a push signal arrives, **Then** no sync or cross-account data access runs.

### Edge Cases

- Push payload arrives while manual sync is already executing (`TaskSyncEngine` single-flight coordination reuses or coalesces cleanly).
- Play Services unavailable or device offline at startup (graceful no-crash fallback).
- Unregistered push tokens after sign-out or account switch must never trigger sync for the wrong account.

## Requirements

### Functional Requirements

- **FR-001**: System MUST install Firebase App Check attestation when Firebase configuration is present, keeping secrets and debug tokens out of version control.
- **FR-002**: Unconfigured checkouts without `app/google-services.json` MUST remain buildable and testable with zero crashes.
- **FR-003**: System MUST support optional silent push wakeups that schedule existing coordinated background sync strictly for the matching signed-in account.
- **FR-004**: Push-triggered sync MUST preserve all conflict-detection, tombstone, and account-isolation guarantees from Features `007`–`009`.

## Success Criteria

- **SC-001**: Clean-checkout unit, lint, and emulator UI tests continue passing with zero Firebase secrets.
- **SC-002**: Multi-device sync convergence occurs automatically when a remote change signal arrives for the active account, with zero duplicate sync jobs and zero cross-account leakage.

## Dependencies

- Depends on Features `008`, `009`, `010`, and `011` (for release Play Integrity signing/app-ID setup).

## Assumptions

- Requires backend Cloud Functions / server-side trigger configuration if push wakeups are enabled beyond client registration; tracked explicitly during Feature `014` planning.
