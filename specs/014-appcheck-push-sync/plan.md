# Implementation Plan: Firebase App Check and Push-Triggered Sync

**Branch**: `feature/014-appcheck-push-sync` | **Date**: 2026-12-22 | **Spec**: [spec.md](./spec.md)

## Summary

Add build-variant Firebase App Check initialization (`DebugAppCheckProviderFactory` in `debug`, `PlayIntegrityAppCheckProviderFactory` in `release`, skipped cleanly when `app/google-services.json` is absent) and owner-guarded silent push sync triggers (`PushSyncSignal`, `HandlePushSyncSignalUseCase`, `PushSyncPayloadParser`, non-exported `FieldOpsMessagingService`) delegating strictly to existing coordinated `SyncRepository.scheduleBackgroundSyncIfNeeded()`.

## Technical Context & Dependencies

- **Official Firebase BoM `35.3.0`** (already in `gradle/libs.versions.toml`, no pre-release dependencies):
  - `com.google.firebase:firebase-appcheck-playintegrity` (`implementation`)
  - `com.google.firebase:firebase-appcheck-debug` (`debugImplementation`)
  - `com.google.firebase:firebase-messaging` (`implementation`)
- **Layering (`AGENTS.md` §5)**:
  - `feature/sync/domain`: `PushSyncSignal`, `HandlePushSyncSignalUseCase` (pure Kotlin).
  - `feature/sync/data/push`: `PushSyncPayloadParser` (pure data payload parser) and `@AndroidEntryPoint FieldOpsMessagingService : FirebaseMessagingService` (`exported = false`).
  - `core/firebase`: `AppCheckInitializer` / `FirebaseAppCheckCoordinator` + build-variant `BuildTypeAppCheckModule` in `src/debug` and `src/release` invoked safely in `FieldOpsApplication.onCreate()`.

## Constitution Check

- **Principle I (`AGENTS.md` §4 & §5 & §10)**: Official Firebase BoM artifacts only, pure-Kotlin domain layer, unconfigured fallback intact, non-exported service (`exported="false"`).
- **Principle II (Test-First)**: Unit tests (`HandlePushSyncSignalUseCaseTest`, `PushSyncPayloadParserTest`, `FirebaseAppCheckCoordinatorTest`) written Red first before production implementation.
- **Principle VII (Simplicity)**: Silent data-message scheduling reuses WorkManager `KEEP` unique work policy and `TaskSyncEngine` single-flight execution without duplicating sync infrastructure.
