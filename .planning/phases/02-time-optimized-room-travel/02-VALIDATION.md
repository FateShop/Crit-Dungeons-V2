---
phase: 02
slug: time-optimized-room-travel
status: planned
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-13
---

# Phase 2 — Validation Strategy

Plans 02-01 through 02-10 now exist; final task IDs and sampling assignments appear in the appended authoritative map. No new implementation or live verification has occurred.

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

The following area summary records missing coverage before execution; the final task map below is authoritative for IDs, waves and commands. No task is green by implication.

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

**Approval:** Independent plan review passed after one revision on 2026-11-13; zero outstanding issues. Execution evidence remains pending.

## Final plan/task map (supersedes draft area table)

Ten plans in nine waves; every row is planned and missing implementation, never implicitly passing. Wave0 is Plan02-01 task1. Existing Phase1 regression runs after each focused suite; full build/isolation after each wave. Actual feedback timing must be measured under60seconds, splitting suites if necessary. Named missing suites fail rather than silently pass; travel-all requires every Phase2 suite.

| Task | Wave | Requirements | Automated command |
|---|---:|---|---|
| 02-01-1 | 1 | MAP-03, TASK-01, NAV-08 | `powershell -NoProfile -Command '& .\gradlew.bat :26.2:controlTest --args=travel-request; if ($LASTEXITCODE -eq 0) { throw "Expected documented RED failure before travel implementation" }'` |
| 02-01-2 | 1 | MAP-03, TASK-01, NAV-08 | `.\gradlew.bat :26.2:controlTest --args=travel-request` |
| 02-01-3 | 1 | MAP-03, TASK-01, NAV-08 | `.\gradlew.bat :26.2:controlTest --args=travel-request` |
| 02-02-1 | 2 | NAV-01, NAV-03, NAV-05, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-geometry` |
| 02-02-2 | 2 | NAV-01, NAV-03, NAV-05, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-geometry` |
| 02-03-1 | 2 | LOAD-01, LOAD-02, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:compileKotlin :26.2:compileJava` |
| 02-03-2 | 2 | LOAD-01, LOAD-02, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-loadout` |
| 02-04-1 | 3 | NAV-01, NAV-03, NAV-04, NAV-05, NAV-08, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-network` |
| 02-04-2 | 3 | NAV-01, NAV-03, NAV-04, NAV-05, NAV-08, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-executor` |
| 02-05-1 | 4 | MAP-03, TASK-01, NAV-01, NAV-02, NAV-03, NAV-05, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-timing` |
| 02-05-2 | 4 | MAP-03, TASK-01, NAV-01, NAV-02, NAV-03, NAV-05, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-learning` |
| 02-06-1 | 5 | NAV-03, NAV-05, NAV-06, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-cache` |
| 02-06-2 | 5 | NAV-03, NAV-05, NAV-06, NAV-07 | `.\gradlew.bat :26.2:controlTest --args=travel-cache` |
| 02-07-1 | 6 | NAV-01, NAV-02, NAV-04, LOAD-02, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-progression` |
| 02-07-2 | 6 | NAV-01, NAV-02, NAV-04, LOAD-02, LOAD-03, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-progression` |
| 02-08-1 | 7 | NAV-08, DIAG-01, TASK-01, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-recovery` |
| 02-08-2 | 7 | NAV-08, DIAG-01, TASK-01, LOAD-04 | `.\gradlew.bat :26.2:controlTest --args=travel-recovery` |
| 02-09-1 | 8 | MAP-03, TASK-01, NAV-01, NAV-05, NAV-06, DIAG-01, LOAD-01, LOAD-02 | `.\gradlew.bat :26.2:controlTest --args=travel-ui` |
| 02-09-2 | 8 | MAP-03, TASK-01, NAV-01, NAV-05, NAV-06, DIAG-01, LOAD-01, LOAD-02 | `.\gradlew.bat :26.2:controlTest --args=travel-ui` |
| 02-10-1 | 9 | MAP-03, TASK-01, NAV-01, NAV-02, NAV-03, NAV-04, NAV-05, NAV-06, NAV-07, NAV-08, LOAD-01, LOAD-02, LOAD-03, LOAD-04, DIAG-01 | `powershell -NoProfile -File scripts/Verify-Phase2.ps1 -Suite Full` |
| 02-10-2 | 9 | MAP-03, TASK-01, NAV-01, NAV-02, NAV-03, NAV-04, NAV-05, NAV-06, NAV-07, NAV-08, LOAD-01, LOAD-02, LOAD-03, LOAD-04, DIAG-01 | `powershell -NoProfile -File scripts/Verify-Phase2.ps1 -Suite Evidence` |
| 02-10-3 | 9 | MAP-03, TASK-01, NAV-01, NAV-02, NAV-03, NAV-04, NAV-05, NAV-06, NAV-07, NAV-08, LOAD-01, LOAD-02, LOAD-03, LOAD-04, DIAG-01 | `powershell -NoProfile -File scripts/Verify-Release.ps1 -Stage Published -EvidencePath docs/releases/v0.2.0-evidence.json` |

## Multi-source coverage audit

| Source | Item | Plans | Status |
|---|---|---|---|
| GOAL | Modeled-time FIFO travel, loadouts, key progression and recovery | 01–10 | COVERED |
| REQ | MAP-03 | 01, 05, 09, 10 | COVERED |
| REQ | TASK-01 | 01, 05, 08, 09, 10 | COVERED |
| REQ | NAV-08 | 01, 04, 08, 10 | COVERED |
| REQ | NAV-01 | 02, 04, 05, 07, 09, 10 | COVERED |
| REQ | NAV-03 | 02, 04, 05, 06, 10 | COVERED |
| REQ | NAV-05 | 02, 04, 05, 06, 09, 10 | COVERED |
| REQ | NAV-07 | 02, 05, 06, 10 | COVERED |
| REQ | LOAD-01 | 03, 09, 10 | COVERED |
| REQ | LOAD-02 | 03, 07, 09, 10 | COVERED |
| REQ | LOAD-03 | 03, 04, 07, 10 | COVERED |
| REQ | LOAD-04 | 03, 04, 07, 08, 10 | COVERED |
| REQ | NAV-04 | 04, 07, 10 | COVERED |
| REQ | NAV-02 | 05, 07, 10 | COVERED |
| REQ | NAV-06 | 06, 09, 10 | COVERED |
| REQ | DIAG-01 | 08, 09, 10 | COVERED |
| CONTEXT | D-10 | 04,06 | COVERED |
| CONTEXT | D-11 | 03,07 | COVERED |
| CONTEXT | D-12 | 03,07 | COVERED |
| CONTEXT | D-13 | 03,07 | COVERED |
| CONTEXT | D-14 | 08 | COVERED |
| CONTEXT | D-15 | 08 | COVERED |
| CONTEXT | D-16 | 09 | COVERED |
| CONTEXT | D-17 | 08,09 | COVERED |
| CONTEXT | D-18 | 01,04,08,09 | COVERED |
| CONTEXT | D-19 | 01,09 | COVERED |
| CONTEXT | D-20 | 01,03,07 | COVERED |
| CONTEXT | D-01 | 02,05 | COVERED |
| CONTEXT | D-02 | 02,09 | COVERED |
| CONTEXT | D-03 | 02,05 | COVERED |
| CONTEXT | D-04 | 02,06 | COVERED |
| CONTEXT | D-05 | 02,05 | COVERED |
| CONTEXT | D-06 | 05 | COVERED |
| CONTEXT | D-07 | 02,06 | COVERED |
| CONTEXT | D-08 | 04,06 | COVERED |
| CONTEXT | D-09 | 04,06 | COVERED |
| RESEARCH | Exact source/artifact ABI and method-body reuse; minimal bridges; historical boundary | 01–04,07,10 | COVERED |
| RESEARCH | Complete finite candidate argument, crouched/slab61block hypothetical targeting and unknowns | 02,05,10 | COVERED |
| RESEARCH | Directed adjacency/degree, room-relative persistent validity, Alpha context and physical separation | 02,05,06 | COVERED |
| RESEARCH | Five-method stateful timing/search, calibration/confidence and variable ping | 04–06 | COVERED |
| RESEARCH | Immutable snapshots/client-thread leases, responsive cancellation and generation fences | 01,02,04,05 | COVERED |
| RESEARCH | Actual server ledger, first-use attribution, cached no-mandatory-per-hop-wait, immediate camera/corrections | 04,06 | COVERED |
| RESEARCH | Authoritative loadout ack/selection, all item IDs, last-safe LCM/RCM and fatal resources | 03,07 | COVERED |
| RESEARCH | Required progression encounters, normal key/door state, no boss or whole-room-clear policy | 05,07 | COVERED |
| RESEARCH | Three no-progress recovery failures, every-failure durable logs/full terminal report/write error | 08 | COVERED |
| RESEARCH | Exact UI contract, existing FIFO/pause/lifecycle/required GUI exception | 01,09,10 | COVERED |
| RESEARCH | Production-backed suites, ABI wrapper, fixture isolation and real floor/UI/runtime matrix | 01,10 | COVERED |

No required source item is missing. Existing exclusions remain Phase3 whole-room policy, Phase4 secret proof/doorway pairs, Phase5 Blood timing/visibility/impossible deadlines and Phase6 automatic modes/post-camp decisions. All53 scope remains binding.

## Dependency and technical gates

02-01(wave1) → {02-02,02-03}(wave2, disjoint owned files/configs) →02-04(wave3)→02-05(wave4)→02-06(wave5)→02-07(wave6)→02-08(wave7)→02-09(wave8)→02-10(wave9). Coordinator establishes dedicated empty mixin configs before parallel domain registration; shared later edits are sequential owner handoffs.

Hard evidence precedes dependent actuation: validated finite-domain rules/hypothetical crouched targeting(02-02), authoritative loadout-ack capability(02-03), supported26.2 network/camera capability(02-04). These differ from per-room coverage and per-edge physical verification. Plan02-01 matrix permits known-safe first-use exploration with incomplete room coverage after applicable capabilities/resources/client leases pass; attributable server confirmation is required. Onward travel additionally requires whole-room coverage. Bootstrap ack/network certificates use controlled existing-Noamm/manual operations with Crit read-only client-thread/session/run/generation-fenced observation, without Crit route actuation. Missing live evidence remains pending; failed gates stop/report without sampled completeness, heuristic acknowledgement or mouse simulation. Full discloses pending gates.

Nyquist revision: 02-02-1 registers and executes travel-geometry with RoomConnectivityTest immediately; 02-02-2 extends that runnable suite with RoomGraphCacheTest. Production-backed 02-05-2 fixture admits a known-safe geometrically valid first-use exploratory segment before room completion, gathers attributable confirmation/new geometry, grows coverage and rejects onward travel until all candidates/pairs are covered. Unsafe/unknown segments and missing capability evidence are rejected. No scope is reduced.

Actual distinct implementation identities and files are recorded by02-01-1 before edits: existing coordinator/map owners retained or explicitly replaced; separate movement/loadout/Clear-Rush implementers remain distinct from each other and researchers. No historical project reuse. Plans include ASVS-L1 relevant STRIDE mitigation registers; high threats are mitigated before action.

## End-of-phase runtime and delivery checks

Plan02-10-2 creates docs/phase2-live-validation.md with actual source/artifact/server/floor/ping/time, attributable observations for every listed manual-only behavior and all seven approved UI-SPEC acceptance groups, including actual HUD/popup captures at normal/small windows and multiple GUI scales. Use explicit applicable F1–F7/M1–M7 PASS/FAIL/unperformed matrix. Alpha availability/authentication/capture are not guaranteed; empirical Alpha evidence is context-labeled. Unperformed checks remain human_needed. Phase1 authentic UI/dungeon acceptance remains pending until actually observed.

Each completed feature/fix requires the compiled26.2 JAR, immutable semantic tag and verified GitHub Release with additions/changes/removals and source/version/dependency evidence. Plan02-10 uses next unused version(normallyv0.2.0), verifies remote tag and independently downloaded asset hash. Independently completed earlier features/fixes use that same protocol immediately; docs/plans/incomplete work get no automatic tag/release. Publication and live behavior are never inferred.

- [x] Approved UI contract present; actual ten-plan/task verification map generated.
- [x] Multi-source goal/15 requirements/20 decisions/research coverage mapped.
- [x] Independent checker approves final plan set: `/root/phase2_checker`, revision 1, zero outstanding issues. Deterministic audit: 15/15 requirements, 20/20 explicit decision IDs in truths, zero same-wave file conflicts. The installed CLI lacks the workflow's decision-coverage command; its frontmatter parser was used for the equivalent deterministic check, alongside independent semantic review.
- [ ] Production suites/wrappers/ABI checks implemented and measured.
- [ ] All automated checks pass and hard certificates have required runtime evidence.
- [ ] Actual floor/UI/runtime outcomes, human_needed limits and publication verified.
- [ ] Set nyquist_compliant/wave_0_complete true only when execution evidence justifies it.
