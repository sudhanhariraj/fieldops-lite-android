# Implementation Plan: Static Analysis and CI Workflow Tooling

**Branch**: `feature/013-static-analysis-ci-tooling` | **Date**: 2026-12-22 | **Spec**: [spec.md](./spec.md)

## Summary

Eliminate the GitHub Actions Node 20 runtime deprecation warning by upgrading `actions/setup-node@v4` to `actions/setup-node@v6` with Node.js `24` in `.github/workflows/android-ci.yml`, codify CI workflow and stable-dependency contracts in `CiWorkflowToolingTest` (verifying zero alpha/pre-release plugins and required build/test/release/rules gates), and keep `detekt` explicitly deferred per `AGENTS.md` §4 & §12 until Detekt 2.0 reaches a stable release supporting Kotlin `2.3.20`.

## Technical Context & Constitution Check

- **Principle I (`AGENTS.md` §4 & §12)**: Enforces stable-only releases (`dev.detekt` `2.0.0-alpha.8` excluded; `1.23.8` incompatible with Kotlin `2.3.20`).
- **Principle II (Test-First)**: `CiWorkflowToolingTest` written Red first asserting Node 24 (`actions/setup-node@v6`) and stable-only catalog compliance before updating `android-ci.yml`.
- **Target Files**:
  - `.github/workflows/android-ci.yml`
  - `app/src/test/kotlin/com/harid/fieldopslite/buildconfig/CiWorkflowToolingTest.kt`
  - `README.md`, `specs/010-testing-hardening-release/verification-matrix.md`, `specs/README.md`
