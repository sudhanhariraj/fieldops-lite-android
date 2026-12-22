# Implementation Plan: Testing, Hardening, and Release Preparation

**Branch**: `feature/010-testing-hardening-release` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from [specs/010-testing-hardening-release/spec.md](spec.md)

## Summary

Audit and verify all shipped FieldOps Lite features (`001`–`009`), close targeted hardening/polish gaps (singular/plural sync & conflict strings + deduplicated `LOCAL_ONLY` copy in `SyncStatusScreen`, add missing `app/proguard-rules.pro`, exclude Room DB from cloud Auto Backup / device transfer), add an end-to-end multi-feature offline/conflict/account-switch lifecycle integration test, generate the complete `001`–`009` requirement traceability matrix and verified screenshots, and update root `README.md` + `specs/README.md` with accurate verification results and known limitations.

## Technical Context

**Language/Version**: Kotlin `2.3.20` on JVM 17
**Primary Dependencies**: Existing stack only. **Zero new dependencies added.**
**Storage & Manifest**: `FieldOpsDatabase` (`version = 2`), hardened `backup_rules.xml` & `data_extraction_rules.xml`, clean `app/proguard-rules.pro`.
**Verification Commands**:
- `.\gradlew.bat spotlessApply` / `.\gradlew.bat spotlessCheck`
- `.\gradlew.bat assembleDebug`
- `.\gradlew.bat assembleRelease`
- `.\gradlew.bat testDebugUnitTest`
- `.\gradlew.bat lintDebug`
- `.\gradlew.bat connectedDebugAndroidTest` (on `Medium_Phone_API_37.0`)
- `android studio analyze-file`, `android analyze`, `android preview render`, live emulator install + walkthrough
**Deferred / Optional Checks**:
- `detekt`: Deferred per `AGENTS.md` §12 (Detekt 1.x lacks Kotlin 2.3 support; 2.x is alpha).
- `tests/firestore-rules/firestore.rules.test.mjs`: Node.js (`v20+`) + Firebase CLI are not installed locally or in GitHub Actions; Firestore Security Rules invariants are documented in `quickstart.md` and paired with Kotlin/Firestore unit contract checks.

## Constitution Check

- **I. `AGENTS.md` Is Binding**: Zero banned dependencies, zero alpha/beta tools, full Definition of Done run after all edits.
- **II. Test-First (NON-NEGOTIABLE)**: Red tests written first (`T001`) for plural copy, deduplicated `LOCAL_ONLY` text, and the end-to-end multi-feature lifecycle integration suite before fixing code (`T002`).
- **III. Clean Architecture Boundaries**: Re-verified across all packages (`domain` remains 100% pure Kotlin; `presentation` has zero `data`/Room/Firebase/WorkManager imports).
- **IV. Spec-Driven Scope**: Strictly addresses testing, hardening, and documentation (`FR-001`–`FR-009`), adding zero unrelated product features.
- **V. Verified Dependencies**: Zero Gradle dependency changes.
- **VI. Complete Features**: Captures verified screenshots across core screens and documents all states and limitations transparently.
- **VII. Simplicity**: Minimal, targeted fixes (`<plurals>`, `proguard-rules.pro`, backup rules) plus clean documentation.

## Project Structure

```text
specs/010-testing-hardening-release/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── verification-matrix.md
├── checklists/
│   └── requirements.md
└── tasks.md

docs/
├── branching-strategy.md
└── screenshots/                # Verified PNG captures from app / previews

app/
├── proguard-rules.pro          # Clean release ProGuard file (referenced by app/build.gradle.kts)
└── src/main/res/
    ├── values/strings.xml      # Proper <plurals> for sync & conflict counts + distinct local-only copy
    └── xml/
        ├── backup_rules.xml
        └── data_extraction_rules.xml
```
