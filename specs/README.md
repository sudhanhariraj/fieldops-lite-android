# FieldOps Lite Specification Backlog

This backlog describes the core v1.0 product in ten independently reviewable features (`001`–`010`), plus a Phase 2 post-v1.0 backlog (`011`–`014`). It is ordered by dependency so implementation can proceed one feature at a time with the `android-speckit-autopilot` skill.

## Feature tracker

| Order | Feature | Depends on | Status | Tasks | PR | Tested / CI | Branch / Notes |
|---|---|---|---|---|---|---|---|
| 001 | [Android application foundation](001-android-foundation/spec.md) | Existing repository | Done (Merged) | 17/17 | PR #1 (Merged) | CI Passed | `feature/001-android-foundation` |
| 002 | [Domain and local persistence](002-domain-local-persistence/spec.md) | 001 | Done (Merged) | 23/23 | PR #3 (Merged) | CI Passed (Build + Unit + UI) | `feature/002-domain-local-persistence` (`9bd2e63`) |
| 003 | [Task management experience](003-task-management-ui/spec.md) | 002 | Done (Merged) | 47/47 | PR #4 (Merged) | CI Passed (Build + Unit + UI) | `feature/003-task-management-ui` (`2d165ad`) |
| 004 | [Modern UI design system & navigation shell](004-ui-design-system/spec.md) | 003 | Done (Merged) | 14/14 | PR #5 (Merged) | CI Passed (Build + Unit + UI) | `feature/004-ui-design-system` (`b9f412d`) |
| 005 | [Modern UI revamp for core screens](005-ui-screens-revamp/spec.md) | 004 | Done (Merged) | 28/28 | PR #7 (Merged) | CI Passed (Build + Unit + UI) | `feature/005-ui-screens-revamp` (`f20a315`) |
| 006 | [Authentication and account management](006-authentication/spec.md) | 002–005 | Done (Merged) | 25/25 | PR #8 (Merged) | CI Passed (Build + Unit + UI) | `feature/006-authentication` (`d83ea3f`) |
| 007 | [Firebase remote data](007-firebase-remote-data/spec.md) | 002, 006 | Done (Merged) | 18/18 | PR #9 (Merged) | CI Passed (Build + Unit + UI) | `feature/007-firebase-remote-data` (`96ab5c7`) |
| 008 | [Offline synchronization engine](008-offline-sync-engine/spec.md) | 002, 006, 007 | Done (Merged) | 21/21 | PR #10 (Merged) | CI Passed (Build + Unit + UI) | `feature/008-offline-sync-engine` (`18cc32f`) |
| 009 | [Conflict resolution and reliability](009-conflict-resolution-reliability/spec.md) | 008 | Done (Merged) | 18/18 | PR #11 (Merged) | CI Passed (Build + Unit + UI) | `feature/009-conflict-resolution-reliability` (`7c5c365`) |
| 010 | [Testing, hardening and release preparation](010-testing-hardening-release/spec.md) | 001–009 | Done (Merged) | 8/8 | PR #12 (Merged) | CI Passed (Build + Unit + UI + Firestore Rules) | `feature/010-testing-hardening-release` (`446b2f0`) |

> **Maintenance note:** Update this table whenever a feature moves to In Progress, passes verification, opens a PR, or merges to `main`. (CI setup PR #2 on `chore/ci-ui-tests` is also merged to `main`.)

## Using the backlog

For each feature, activate its `spec.md` with Spec Kit, complete clarification, then use the autopilot workflow to produce and review that feature's `plan.md` and `tasks.md`. Keep work within that feature and follow the task order. Do not start implementation until the plan and task list have been reviewed and approved.

The feature specifications state user needs and observable behavior. Technical plans must follow the repository's `AGENTS.md` and `.specify/memory/constitution.md`. In particular, the repository currently requires `minSdk 28`; the earlier backlog prompt's `minSdk 26` is not adopted. Plans must also use the existing single `:app` module, Navigation 3, Kotlin, Compose, Hilt/KSP, and the other binding repository rules.

## Decisions to resolve during clarification

The account ownership and anonymous local-task policy must be decided in Feature 002 and carried consistently into Feature 006 before remote synchronization is planned. The specifications mark that decision as unresolved rather than choosing a data migration or data-loss policy implicitly. Other marked product questions (such as authentication method and tombstone retention) should be answered when their feature is clarified.

## Backlog status

- **Completed & merged**: Features `001` (PR #1), `002` (PR #3), `003` (PR #4), `004` (PR #5), `005` (PR #7), `006` (PR #8), `007` (PR #9), `008` (PR #10), `009` (PR #11), `010` (PR #12), `011` (PR #13), and `012` (PR #14).
- **Phase 2 Backlog (`011`–`014`)**: `011`–`013` (`Done (Merged)`), `014` (`6/6` tasks, `Done (PR Open)` on `feature/014-appcheck-push-sync`).

## Phase 2 — Post-v1.0 Backlog

| Order | Feature | Depends on | Status | Tasks | PR | Tested / CI | Branch / Notes |
|---|---|---|---|---|---|---|---|
| 011 | [Release hardening, R8 minification & Play distribution](011-release-r8-distribution/spec.md) | 010 | Done (Merged) | 7/7 | PR #13 (Merged) | CI Passed (R8 + Build + Unit + UI + Firestore Rules) | `feature/011-release-r8-distribution` (`372a5aa`) |
| 012 | [Account deletion and remote data erasure](012-account-deletion/spec.md) | 006–010 | Done (Merged) | 7/7 | PR #14 (Merged) | CI Passed (Build + 162 Unit + 59 UI + 6 Firestore Rules) | `feature/012-account-deletion` (`b57a773`) |
| 013 | [Static analysis and CI workflow tooling](013-static-analysis-ci-tooling/spec.md) | 010 | Done (Merged) | 3/3 | PR #15 (Merged) | CI Passed (Build + 165 Unit + UI + Node 24 Firestore Rules; Detekt deferred until stable 2.0) | `feature/013-static-analysis-ci-tooling` (`cba4b28`) |
| 014 | [Firebase App Check and push-triggered sync](014-appcheck-push-sync/spec.md) | 008–011 | Done (PR Open) | 6/6 | — | Pending CI (Local: R8 APK/AAB + `:app:analyzeReleaseR8Config` + 173 Unit + 59 Emulator Passed) | `feature/014-appcheck-push-sync` |
