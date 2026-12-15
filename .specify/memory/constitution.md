# FieldOps Lite Constitution

## Core Principles

### I. AGENTS.md Is Binding

All technical rules (stack, architecture, library policy, coding standards, Definition of Done) live in `AGENTS.md` at the repository root and are binding on every spec, plan, task and implementation. This constitution does not duplicate them. If a plan, task or piece of code conflicts with `AGENTS.md`, work stops and the conflict is raised for a decision.

### II. Test-First (NON-NEGOTIABLE)

Every behavior change follows Red, Green, Refactor. A failing test is written and observed failing before implementation code exists. Tests are never deleted or weakened to make a build pass. Each functional requirement in a spec maps to at least one named test.

### III. Clean Architecture Boundaries

MVVM with Clean Architecture, package-by-feature. The dependency rule is `presentation -> domain <- data`, and `domain` stays pure Kotlin. ViewModels reach data only through use cases. Framework types (Firebase, Room, Compose, Android) never enter `domain`. A change that violates a boundary is rejected, not worked around.

### IV. Spec-Driven Scope

Nothing is built that is not in an approved spec. Specs describe what and why, not technology. Plans describe how and must conform to Principle I. Tasks derive from plans, are small, and are ordered with tests before implementation. Spec, plan and constitution changes require explicit owner approval.

### V. Verified Dependencies

Libraries are official, stable releases only, with versions looked up from the official source at the time of use. Pre-release versions and new dependencies require explicit owner approval with a stated reason.

### VI. Complete Features

A feature is complete only when it covers all applicable states (loading, empty, error and offline); is accessible (content descriptions, touch targets, font scaling); supports edge-to-edge and adaptive layouts; and has light/dark previews and tests at every affected layer.

### VII. Simplicity

Prefer the simplest design that satisfies the spec and the principles above. Complexity (extra modules, abstractions, layers of indirection) must be justified in the plan and is removed if the justification does not hold up.

## Quality Gates

A task is done only when the build, unit tests, lint, formatting and static analysis (once configured) checks defined in `AGENTS.md` all pass and have actually been run, and the task is marked complete in `tasks.md`. `/speckit-analyze` is run before a feature is considered finished, and unresolved inconsistencies block completion.

## Governance

This constitution takes precedence over convenience and over agent suggestions. Amendments require the owner's explicit approval, a version bump, and a note describing the change. Conflicts between this constitution and `AGENTS.md` are resolved by amending one of them deliberately, never by ignoring either.

**Version**: 1.0.1 | **Ratified**: 2026-12-14 | **Last Amended**: 2026-12-15
