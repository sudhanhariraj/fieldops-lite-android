# FieldOps Lite Specification Backlog

This backlog describes the product in eight independently reviewable features. It is ordered by dependency so implementation can proceed one feature at a time with the `android-speckit-autopilot` skill.

## Feature tracker

| Order | Feature | Depends on | Status | Tasks | PR | Tested / CI | Branch / Notes |
|---|---|---|---|---|---|---|---|
| 001 | [Android application foundation](001-android-foundation/spec.md) | Existing repository | Done (Merged) | 17/17 | PR #1 (Merged) | CI Passed | `feature/001-android-foundation` |
| 002 | [Domain and local persistence](002-domain-local-persistence/spec.md) | 001 | Done (Merged) | 23/23 | PR #3 (Merged) | CI Passed (Build + Unit + UI) | `feature/002-domain-local-persistence` (`9bd2e63`) |
| 003 | [Task management experience](003-task-management-ui/spec.md) | 002 | In Review (PR Open) | 47/47 | Open (targeting `main`) | Local + Emulator Gates Passed | `feature/003-task-management-ui` |
| 004 | [Authentication and account management](004-authentication/spec.md) | 002, 003 | Yet to be done (Draft) | — | — | — | Ready for Spec Kit clarify after 003 |
| 005 | [Firebase remote data](005-firebase-remote-data/spec.md) | 002, 004 | Yet to be done (Draft) | — | — | — | Pending 004 |
| 006 | [Offline synchronization engine](006-offline-sync-engine/spec.md) | 002, 004, 005 | Yet to be done (Draft) | — | — | — | Pending 004, 005 |
| 007 | [Conflict resolution and reliability](007-conflict-resolution-reliability/spec.md) | 006 | Yet to be done (Draft) | — | — | — | Pending 006 |
| 008 | [Testing, hardening and release preparation](008-testing-hardening-release/spec.md) | 001–007 | Yet to be done (Draft) | — | — | — | Final hardening after 001–007 |

> **Maintenance note:** Update this table whenever a feature moves to In Progress, passes verification, opens a PR, or merges to `main`. (CI setup PR #2 on `chore/ci-ui-tests` is also merged to `main`.)

## Using the backlog

For each feature, activate its `spec.md` with Spec Kit, complete clarification, then use the autopilot workflow to produce and review that feature's `plan.md` and `tasks.md`. Keep work within that feature and follow the task order. Do not start implementation until the plan and task list have been reviewed and approved.

The feature specifications state user needs and observable behavior. Technical plans must follow the repository's `AGENTS.md` and `.specify/memory/constitution.md`. In particular, the repository currently requires `minSdk 28`; the earlier backlog prompt's `minSdk 26` is not adopted. Plans must also use the existing single `:app` module, Navigation 3, Kotlin, Compose, Hilt/KSP, and the other binding repository rules.

## Decisions to resolve during clarification

The account ownership and anonymous local-task policy must be decided in Feature 002 and carried consistently into Feature 004 before remote synchronization is planned. The specifications mark that decision as unresolved rather than choosing a data migration or data-loss policy implicitly. Other marked product questions (such as authentication method and tombstone retention) should be answered when their feature is clarified.

## Backlog status

- **Completed & merged**: Features `001` (PR #1) and `002` (PR #3).
- **In review (PR open)**: Feature `003` (`feature/003-task-management-ui`) has all `47/47` tasks checked, all local and emulator verification gates passed, and an open PR targeting `main`.
- **Yet to be done**: Features `004`–`008` (draft specs ready for sequential Spec Kit clarification and planning).
