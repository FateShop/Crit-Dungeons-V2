---
phase: 02
slug: time-optimized-room-travel
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-13
---

# Phase 2 — Validation Strategy

Draft from `02-RESEARCH.md`; task IDs and sampling assignments must be finalized against PLAN files after the UI contract gate. No new implementation or live verification has occurred.

## Test Infrastructure

| Property | Value |
| --- | --- |
| Framework | Existing Kotlin executable control harness |
| Config file | `build.gradle.kts`; `src/controlTest/kotlin/crit/ControlTestMain.kt` |
| Quick run command | `.\gradlew.bat :26.2:controlTest` |
| Full suite command | `.\gradlew.bat :26.2:controlTest :26.2:build :26.2:verifyControlFixtureIsolation` |
| Integration checks | `powershell -NoProfile -File scripts/Verify-Phase1.ps1` |
| Runtime | Not measured in this research; record during execution |

Use JDK 25 and the exact dependency hash in `02-RESEARCH.md`. Existing commands regress Phase 1; new travel tests must be added and registered before claiming Phase 2 coverage.

## Sampling Rate

- After each meaningful implementation task: run its production-backed suite and existing `:26.2:controlTest` regression.
- After each wave: run full target suite and compile relevant bridges.
- Before phase verification: all automated gates green; disclose unperformed live acceptance.
- Target focused feedback within 60 seconds, split suites if measured runtime exceeds this; mapping itself has no arbitrary total cutoff.

## Per-Task Verification Map

Plans do not exist yet. Planner must replace this coverage map with actual task IDs, waves, threat references, commands and file existence after producing plans. No task is green by implication.

| Area | Requirement | Test type | Automated command | Status |
| --- | --- | --- | --- | --- |
| FIFO, map hit-tests, cancellation and resume | MAP-03, TASK-01 | Production-backed harness/adapter fixtures | Extend `:26.2:controlTest` | Missing Phase 2 coverage |
| Complete geometry, costs and all movement methods | NAV-01, NAV-03, NAV-04 | Enumeration, search, transform and boundary fixtures | Extend `:26.2:controlTest` | Missing Phase 2 coverage |
| Key/door progression and encounter policy | NAV-02 | Production adapters with observed-state fixtures | Extend `:26.2:controlTest` | Missing Phase 2 coverage |
| Network sequencing, first-use verification, cache validity | NAV-05, NAV-06, NAV-07 | ABI checks and action/response fixtures | New Phase 2 wrapper; not yet implemented | Missing |
| Confirmed loadout and required resources | LOAD-01, LOAD-02, LOAD-03, LOAD-04 | ABI checks and success/rejection/ambiguity fixtures | New Phase 2 wrapper and harness coverage | Missing |
| Three-failure recovery and every-failure logging | NAV-08, DIAG-01 | Production-backed fault injection/schema assertions | Extend `:26.2:controlTest` | Missing Phase 2 coverage |

## Wave 0 Requirements

- Register production-backed movement/model/cache, loadout, progression, recovery/logging and map-dispatch tests in the existing harness or a justified adjacent source set.
- Add exact dependency bridge checks and a reproducible Phase 2 verification wrapper; document actual commands in plans.
- Bind each task to its automated check, dependencies and threat model. No three consecutive tasks without automated verification.
- Keep fixtures isolated from production release archives using the existing isolation gate.

## Manual-Only Verifications

| Behavior | Requirement | Why manual/live | Instructions |
| --- | --- | --- | --- |
| Actual server movement acceptance, crouched/slab targets and predictive camera | NAV-03–07 | Local fixtures cannot prove server acceptance | Record target-version action/response evidence, all methods, varying observed ping and correction paths. |
| Actual loadout acknowledgement/rejection and progression combat | NAV-02, LOAD-01–04 | Menu closure/clicks cannot prove gear applied | Observe attributable application/rejection, missing-resource stops, LCM/RCM encounter switching, keys and normal doors. |
| Lifecycle and failure behavior while traveling | TASK-01, NAV-08, DIAG-01 | Integrated live client/world state | Queue multiple rooms; pause/revive/revalidate; inject recoverable and terminal failures; Esc/boss entry clears; inspect every-failure and terminal records. |
| HUD/popup presentation | MAP-03; D-16–D-19 | Requires rendered UI | Follow forthcoming Phase 2 UI-SPEC, small window/GUI scale, popup pause and truthful progress states. |
| Supported floor scope | Applicable phase requirements | Geometry/mechanics vary | Record F1–F7/M1–M7 evidence or explicitly list unperformed cases; Alpha observations do not certify future behavior. |

## Validation Sign-Off

- [ ] UI contract present and plans generated/checked.
- [ ] Actual per-task verification map finalized.
- [ ] Missing production-backed suites and ABI checks implemented.
- [ ] Sampling continuity and measured feedback latency verified.
- [ ] All automated checks pass; live results and limits recorded separately.
- [ ] `nyquist_compliant: true` set only when justified.

**Approval:** Pending plan creation and validation review.
