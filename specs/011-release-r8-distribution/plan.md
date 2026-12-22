# Implementation Plan: Release Hardening, R8 Minification, and Play Distribution

**Branch**: `feature/011-release-r8-distribution` | **Date**: 2026-12-22 | **Spec**: [spec.md](./spec.md)

## Summary

Enable full R8 code optimization (`optimization { enable = true }` on AGP 9.5.3, turning on shrinking, obfuscation, resource shrinking, and `proguard-android-optimize.txt`), add optional externalized release signing via `FIELDOPS_KEYSTORE_*` environment variables / CI secrets or untracked `keystore.properties` with clean unsigned fallback, add automated CI `assembleRelease` / `bundleRelease` + optional signing + `mapping.txt` artifact upload, audit R8 keep rules (`:app:analyzeReleaseR8Config` + `r8-analyzer`) and Google Play policy readiness (`play-policy-insights`), and verify core app flows directly on an R8-shrunk release APK running in the Android emulator.

## Technical Context

- **Build System**: Gradle Kotlin DSL, AGP `9.5.3` (`>= 9.3.0`, supporting `optimization { enable = true }` DSL and `:app:analyzeReleaseR8Config`), Kotlin `2.3.20`, KSP `2.3.15`
- **No New Libraries**: Zero runtime or test dependencies added (`AGENTS.md` §4 compliant)
- **Target SDK / Min SDK**: `compileSdk = 37`, `targetSdk = 37`, `minSdk = 28`
- **Versioning**: Keep `versionCode = 1`, `versionName = "1.0"` (`v1.0.0` tagged on `main` post-merge)
- **Clean Architecture Boundary Check**: Release build configuration, CI workflows, R8 config, and release verification tests introduce zero Kotlin dependencies in `domain` or `presentation` and leave existing layer boundaries intact

## Constitution Check

- **Principle I (`AGENTS.md` binding)**: Uses only existing AGP 9.5.3 + official GitHub Actions + JUnit 5; zero committed keystores/secrets.
- **Principle II (Test-First)**: `ReleaseDistributionConfigTest` written Red first to verify `.gitignore`, `app/build.gradle.kts` (`optimization { enable = true }`, externalized signing, `versionCode`/`versionName`), and `app/proguard-rules.pro` safety before applying build changes.
- **Principle III (Clean Architecture)**: Pure build/CI/ops feature; zero domain/presentation boundary changes.
- **Principle IV (Spec-Driven Scope)**: Matches `011-release-r8-distribution/spec.md` Clarifications strictly.
- **Principle VII (Simplicity)**: Single `optimization { enable = true }` block + compact signing resolver helper inside `app/build.gradle.kts` without extra Gradle plugins.

## Project Structure & Target Files

```text
.gitignore                                               # Ignore *.jks, *.keystore, *.p12, keystore.properties
.github/workflows/android-ci.yml                         # Build assembleRelease/bundleRelease, optional CI secrets signing, upload mapping.txt
app/build.gradle.kts                                     # AGP 9.3+ optimization { enable = true }, proguard-rules.pro, optional signingConfig
app/proguard-rules.pro                                   # Audited minimal keep rules (consumer rules preserved, no broad wildcards)
app/src/test/kotlin/com/harid/fieldopslite/buildconfig/
  ReleaseDistributionConfigTest.kt                       # Contract tests for FR-001, FR-003, FR-004, SC-003
README.md                                                # Updated R8 minification, externalized signing, mapping.txt, Play Data Safety notes
specs/011-release-r8-distribution/quickstart.md          # Repeatable release build, signing, R8 check, and post-merge tagging steps
specs/010-testing-hardening-release/verification-matrix.md # Keep consolidated traceability accurate alongside Feature 011 summary
specs/README.md                                          # Feature 011 Done (PR Open) status update
```
