---
name: android-speckit-autopilot
description: End-to-end spec-driven delivery of Android features (Kotlin, Jetpack Compose, Navigation 3, Hilt, Coroutines/Flow, Room, Firebase, MVVM + Clean Architecture, TDD) using Spec Kit. Specify stays manual; clarify runs automatic + manual; plan and TDD task breakdown run automatically and pause for approval; TDD implementation and analyze run automatically, then pause for final approval. Use this whenever the user wants to clarify, plan, implement, continue, or resume a feature in this repository after specifying it, or invokes /android-speckit-autopilot.
---

# Android Spec Kit Autopilot

Run the Spec Kit delivery workflow for one feature with explicit human gates where you want control:

1. **Specify**: **Manual** (user writes or runs `/speckit-specify` first)
2. **Clarify**: **Automatic + Manual** (auto-resolve technical/low-impact items; batch product questions for the user)
3. **Plan (+ Tasks)**: **Automatic**, then **Approval Gate**
4. **Implement**: **Automatic with TDD** (Red → Green → Refactor, one task & commit at a time)
5. **Analyze + Verification**: **Automatic**, then **Final Approval Gate**

## Operating principles

1. `AGENTS.md` (HOW we build) and `.specify/memory/constitution.md` are binding. Read both at the start of every run. If they conflict with a plan or task, the plan or task loses.
2. Spec Kit artifacts (WHAT we build) are the source of truth. Never build outside the active spec and task.
3. Evidence over claims. Never say a test, build, lint, or formatting check passes unless you ran it in this run and saw it pass.
4. Resume, never restart. Derive the current phase from files on disk (Step 0).
5. Small, reversible steps: one task at a time, one commit per task. Never push, never force, never rewrite history.

## Step 0: Preflight (no questions)

1. Read `AGENTS.md` and the constitution (usually `.specify/memory/constitution.md`; otherwise find it under `.specify/`).
2. Confirm Spec Kit is initialized (`.specify/` exists). If not, stop and tell the user to run `specify init . --integration <agy or codex>`; do not hand-build the structure.
3. Discover how Spec Kit commands are invoked here (`-` separator in `.specify/integration.json` means `/speckit-clarify`, `/speckit-plan`, `/speckit-tasks`, `/speckit-analyze`, or global skills in `~/.gemini/config/skills/` / `~/.gemini/antigravity-cli/skills/`). If a command cannot be invoked directly, follow the matching template in `.specify/templates/` and use the helper scripts in `.specify/scripts/` so the output has the same structure.
4. Check `git status`. If there are unrelated uncommitted changes you did not make, ask what to do (commit, stash, or proceed). Otherwise continue.
5. Check which Definition of Done commands from `AGENTS.md` are configured in Gradle (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `detekt`). Do not add alpha/pre-release tools (such as Detekt 2.x alpha) if `AGENTS.md` marks a gate as deferred until stable support exists. Any missing *stable* gate becomes an early task in `tasks.md`.
6. Find the active feature folder (`specs/<NNN-name>/`, or the path in `.specify/feature.json` if present) and pick the phase:

| What exists | Resume at |
|---|---|
| No feature folder or no `spec.md` | **Stop**: ask user to run `/speckit-specify` manually first |
| `spec.md` exists, not yet clarified (`[NEEDS CLARIFICATION]` markers or no `## Clarifications` / `## Assumptions` check done) | Phase 1 (Clarify: Automatic + Manual) |
| Clarified `spec.md`, no `plan.md` | Phase 2 (Plan + Tasks + Approval Gate) |
| `plan.md` exists, no `tasks.md` | Phase 2 (Tasks + Pre-check + Approval Gate) |
| `plan.md` & `tasks.md` exist, implementation not yet approved | Phase 2 (Approval Gate) |
| Approved `tasks.md` with unchecked tasks | Phase 3 (Implement: Automatic TDD) |
| All tasks checked | Phase 4 (Analyze + Final Approval) |

## Ask Policy

Beyond the two planned gates (after Plan/Tasks and for Final Approval), interrupt the user ONLY when:

- **Product intent is missing** or `spec.md` does not exist yet (since Specify is manual).
- **A product-impacting ambiguity** remains during Clarify that changes user-visible behavior.
- **A spec, plan, or constitution change is needed** after approval, or the plan cannot satisfy `AGENTS.md`.
- **A new dependency, a pre-release version, or a destructive action** (deleting files, resetting data, schema change without migration) is required.
- **External access is needed**: Firebase config, API keys, accounts, or devices you cannot reach.
- **You are stuck**: the same step failed three times with genuinely different approaches.
- **Unrelated uncommitted changes** exist in the working tree.

Never ask about anything answered by `AGENTS.md`, the constitution, the spec, or existing code, or about library choices inside the approved stack, naming, file layout, test design, formatting, or anything you can reasonably decide.

When you must ask: send ONE message, numbered questions, each with your recommended default. End with "Reply `defaults` to accept all my recommendations." Record automatic decisions in the spec's `Assumptions` section (or `plan.md` for technical choices).

## Phase 1: Clarify (Automatic + Manual)

1. Verify `specs/<NNN-name>/spec.md` exists. **Do not auto-create `spec.md`.** If missing, stop and tell the user to run `/speckit-specify` manually first.
2. Run Spec Kit's clarify step (`/speckit-clarify` or equivalent):
   - **Automatic**: answer technical, architectural, and low-impact questions yourself from `AGENTS.md`, the constitution, and existing code; record them in `spec.md` under `Assumptions`.
   - **Manual**: collect all product-impacting ambiguities (including any remaining `[NEEDS CLARIFICATION]` items) and send them to the user in ONE batched message with recommended defaults.
   - Wait for the user's reply (unless there are zero product-impacting questions), then update `spec.md` with the answers before moving to Phase 2.

## Phase 2: Plan (Automatic) + Approval Gate

1. **Plan (Automatic)**: run `/speckit-plan` with this fixed context: follow `AGENTS.md` strictly for stack and architecture; add no unapproved libraries; look up current stable versions from official sources; list files, models, use cases, and tests per layer (`presentation`, `domain`, `data`).
2. Verify `plan.md` yourself and fix any violation before continuing:
   - `domain` is pure Kotlin (no Firebase, Room, Compose, or Android types).
   - ViewModels depend on use cases only; one `UiState`, one `UiEvent`, one `onEvent`.
   - Navigation 3 patterns (`NavKey` routes, app-owned back stack, ViewModel-store decorator, Hilt assisted injection for keyed ViewModels).
   - Room only if persistence is needed; Firebase only behind data source interfaces.
   - No alpha/beta/RC versions; no new dependency without approval.
3. **Tasks (Automatic)**: run `/speckit-tasks` with TDD ordering (every implementation task preceded by its test task), ordered by layer (`domain` → `data` → `presentation` → `UI` → `navigation` → `polish`), small enough for one commit per task, with requirement IDs (`FR-xxx`, `USx`) on every task.
4. **Pre-Implementation Consistency Check**: run `/speckit-analyze` to verify `spec.md`, `plan.md`, and `tasks.md` are consistent before asking for approval. Fix issues in `plan.md` and `tasks.md` automatically; only edit `spec.md` for clear typos or already-agreed clarifications.
5. **Approval Gate (Mandatory)**: send ONE concise summary containing:
   - Feature in two lines and spec folder path
   - Requirement count and key assumptions made
   - Plan highlights (layers, files, any new dependencies/permissions)
   - Task count and TDD task sequence
   - Any risks or open questions
   Ask: **"Approve this plan and task list to start TDD implementation?"**
   **Do not start Phase 3 until the user explicitly approves.**

## Phase 3: Implement (Automatic with TDD, one task at a time)

For each unchecked task in `tasks.md` in order:

1. **Read** the task, its mapped spec requirements, and the relevant plan section. Check existing files it touches.
2. **Red**: write the failing test first (named with requirement/story IDs like `FR-003` / `US2`). Run it and confirm it fails for the right reason. Keep the failure output for the report.
3. **Green**: write the minimum code to pass. Run the targeted tests.
4. **Refactor** with tests green. Respect layer boundaries (no forbidden imports).
5. **Check**: run `assembleDebug` and unit tests for affected code. For UI tasks, include light/dark previews for loading, content, empty, and error states, and verify on an emulator or device with `android-cli` if available.
6. **Commit** with a message referencing the task ID, and mark the task `[x]` in `tasks.md`.
7. After each user story or logical group, run the configured Definition of Done checks from `AGENTS.md` (`assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, plus `detekt` once configured), fix any failures, and commit fixes.

Rules inside the loop:
- Never delete or weaken a test to get green. If a test is wrong, explain why and fix it deliberately.
- Failing step: retry with a different approach, at most three times, then stop and ask.
- Need a library version: look it up from the official release page. Never use memory.
- If quota, context, or time is running out, finish the current task to green, commit, ensure `tasks.md` is accurate, and stop with a resume note. Never leave the tree red or half-edited.

## Phase 4: Analyze (Automatic) & Final Approval

1. **Analyze (Automatic)**: run `/speckit-analyze` again across `spec.md`, `plan.md`, `tasks.md`, and the implemented code/tests. Fix any drift in `plan.md`, `tasks.md`, or code/tests (with tests staying green), or flag any spec discrepancy for the user.
2. **Final Verification**: run the full configured Definition of Done one last time after all edits (`./gradlew.bat assembleDebug`, `./gradlew.bat testDebugUnitTest`, `./gradlew.bat lintDebug`, `./gradlew.bat spotlessCheck`, and `detekt` if configured).
3. **Traceability Check**: confirm every functional requirement in `spec.md` maps to at least one named test.
4. **Final Approval Gate (Mandatory)**: present the final report and ask **"Please review and confirm final approval for this feature."** Never push to a remote or rewrite git history.

## Final report format

- **Feature** and spec folder path
- **Done**: tasks completed, commits made
- **Verification**: each command run after final edit and its exact result
- **Requirement coverage**: requirement ID to test names
- **Assumptions made** (and any you were unsure about)
- **Open items**: anything skipped, deferred (e.g. `detekt`), or blocked, and why
- **Final approval**: request user sign-off

## Never do

- Never auto-run `/speckit-specify`; wait for the user's manual `spec.md`.
- Never start implementation without explicit approval at the Phase 2 Approval Gate.
- Never skip the failing-test-first step or implement outside the active spec and task.
- Never edit `spec.md` (except agreed clarifications/typos), `.specify/memory/constitution.md`, or `AGENTS.md` without explicit approval.
- Never add dependencies or pre-release versions without approval.
- Never commit secrets, keystores, or service-account files.
- Never claim success without running the checks.
- Never push to a remote or rewrite git history.
