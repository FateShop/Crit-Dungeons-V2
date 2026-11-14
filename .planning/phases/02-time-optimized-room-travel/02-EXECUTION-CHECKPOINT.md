---
phase: 02-time-optimized-room-travel
status: blocked
updated: "2026-11-14T02:04:27Z"
completed-plans: [02-01]
incomplete-plans: [02-02, 02-03, 02-04, 02-05, 02-06, 02-07, 02-08, 02-09, 02-10]
---

# Phase 2 execution checkpoint — technical evidence gates

Phase 2 has **1/10 plans complete**. Plan 02-01 request/inspection behavior is
verified; it does not establish complete travel. Plan 02-02 task 1 is blocked
before finite-domain certification. Independent Plan 02-03 has a tested native
settings/read-only observation slice, but **both of its tasks remain incomplete**.
Plans 02-04 onward depend on the unfinished Wave 2 gates and were not dispatched.
No requirement was silently weakened or marked complete to bypass these gates.

## Source and ownership

Current source branch: `main`; no new branch was created. Distinct map,
movement, loadout, Clear/Rush and shared-coordinator identities/file ownership
remain recorded in `docs/implementation-ownership.md`. All work was confined to
this repository and intended dependencies. The pre-existing untracked Phase 1
`01-PATTERNS.md` remains untouched.

| Slice | Commits | Actual outcome |
| --- | --- | --- |
| Completed 02-01 | `1de8480`, `144fe24`, `6b55d79`, `00a69e2`; summary `7dfd049`; tracker `6aa318c` | Real map-selected FIFO objectives, read-only inspection and strict evidence admission |
| Blocked 02-02 | `325aca6` | Dependency/source findings and concrete finite-domain/targeting blockers documented; 0/2 tasks complete |
| Partial 02-03 RED | `c74a6a0` | Real production observation journal failed a stale-generation test before GREEN |
| Partial 02-03 implementation | `bff1697`, shared support `5f23c3c` | Native integer settings and fenced read-only existing-Noamm loadout observer; no automatic selection/application service |
| Partial 02-03 evidence | `944ece3` | Exact ABI/source, collector limitations, tests and capture handoff documented; 0/2 tasks complete |

There is deliberately no `02-02-SUMMARY.md` or `02-03-SUMMARY.md`: neither plan
met its full acceptance criteria. On resumption, read this checkpoint before
applying the generic missing-summary recovery gate. These known partial commits
must be inspected and continued, not blindly re-executed or reverted. Existing
meaningful RED/GREEN evidence for the partial collector must not be fabricated
again or interpreted as completion of authoritative application handling.

## Gate 1 — complete finite movement model and hypothetical targeting

Read `docs/phase2-movement-model.md` and `docs/phase2-targeting-evidence.md`.
One center ray per target block is not a completeness argument: the documented
off-center visibility counterexample shows how another ray can reach a target
whose center ray is obstructed. Walking, jumping, ordinary AOTV, Wither Impact,
surface settling and manual movement introduce noncanonical departures whose
validity and modeled-time possibilities also require preservation.

The missing artifact is a complete finite representative reduction or equivalent
exact method, with a proof covering the approved five-method domain, crouched
origins, support heights/slabs, all relevant rays and validity/timing boundaries.
No such proof was established here; this is not a proof of impossibility.
No sampled room graph, fake completeness certificate, duplicate targeting
algorithm or physical probe was substituted.

Next movement work must establish that argument, implement and independently
check its enumerator, then compare the minimal existing-Noamm hypothetical
targeting bridge in the actual 26.2 runtime, including pending ZeroPingCamera,
uncrouched live pose, slabs and the 61-block boundary. Actual room coverage and
first-use server confirmation remain separate after domain validation.

## Gate 2 — authoritative current-operation loadout application

Read `docs/phase2-loadout-evidence.md`. Exact source/body inspection establishes
Noamm selection and eligibility behavior, not a semantic applied-loadout
acknowledgement. No attributable authenticated target-runtime success/rejection
trace was observed. Menu closure, sending a selection, generic inventory updates,
local prediction, arbitrary delays and message fingerprints cannot certify it.

The partial collector now provides a safe way to acquire evidence:

1. Use an authenticated **Minecraft 26.2** client with the intended Noamm
   **1.3.5 cheat** dependency. The intermediate addon below has **not** been
   installed; installation/target launch and real capture are still outstanding.
2. In Noamm's existing Crit Addons tab, enable **Travel Loadouts** and queue a
   known room in the map. Close the map normally. The active request supplies
   read-only capture identity; missing runtime dependency/server identity blocks
   capture. All movement gates still remain unsatisfied.
3. Use Noamm's existing `/loadout` manually. A genuine received loadout menu
   begins observation; use the existing selection control while retaining
   attributable pre-state, slot/container identity and ordered responses.
   The observer sends no commands/clicks, closes no screens, and never issues
   APPLIED/VALID. It cannot infer whether an outgoing click was human-generated.
4. Inspect the actual on-screen response and equipment state alongside the
   bounded journal. Existing `PogObject` writes to
   `config/NoammAddons/crit-loadout-observations.json` under that target
   Minecraft directory **only if capture and persistence actually succeed**.
   No trace file is claimed to exist yet. Raw private/player chat is not saved;
   response fingerprints alone cannot establish message semantics.
5. Establish a success/rejection predicate that distinguishes the **current**
   selection and relevant loadout components. Then complete the existing-Noamm
   bridge, operation-attributable application service, item/resource audit and
   recorded success/rejection/ambiguity tests. A prior bootstrap success never
   substitutes for later selections' own application evidence.

The collector is bounded to 256 events per session and eight process sessions;
capacity, duplicate selections, off-thread gaps or stale/cancelled context are
explicitly incomplete/ambiguous. GUI/manual observation is not an action lease.

## Actual automated verification

JDK 25 is Prism's `java-runtime-epsilon`. Intended installed dependency SHA256:
`6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.

| Check | Actual result |
| --- | --- |
| 02-01 production-backed travel-request | GREEN, 5 seconds; final rerun 4 seconds |
| 02-01 map-layout | PASS, 16 seconds |
| 02-01 all/build/fixture isolation | PASS, 10 seconds |
| 02-03 production collector RED | Expected stale-generation assertion failure, 10 seconds |
| 02-03 travel-loadout | GREEN, 5 seconds; final focused rerun 4 seconds |
| 02-03 existing all + native Kotlin/Java compile | PASS, 7 seconds |
| 02-03 build + fixture isolation | PASS, 5 seconds; final exact-source rerun 4 seconds |

Loadout tests execute the actual pure collector and check current operation,
run/request/generation/hash/server/menu/slot fencing, cancellation, ambiguity,
bounded storage, defensive snapshots and absence of inferred application.
Inputs are deterministic fixtures, not successful live server traces. Native
settings presentation/persistence and packet event integration compile but
remain untested in the actual target client. Phase 1 authentic UI/dungeon
acceptance also remains pending.

## Intermediate artifact, not a release

Local build output: `build/libs/Crit Addons-0.1.0-26.2-cheat.jar`, 210680 bytes.
SHA256 after the final partial-collector build:
`0B4F5413E45A6D56BD4A9ECC3707D4BF13AC09B2D58CD1C71DAD1E60A165BEB6`.
It was built from the source now committed through `5f23c3c` and is an
**intermediate development artifact**, not the immutable previously published
v0.1.0 release asset. It was not installed, uploaded, tagged or released.
No new completed-feature release is justified while the phase's hard behavior
remains incomplete. Do not overwrite or describe the published v0.1.0 asset as
this intermediate JAR.

## Resume order

Resolve the finite representative/proof and live hypothetical-targeting gates
for 02-02; collect authenticated existing-Noamm loadout traces and finish 02-03.
Continue each from its current source/evidence rather than restarting completed
partial work. Only then dispatch 02-04 and later dependent plans. Update this
checkpoint and STATE with actual outcomes; no generic approval may stand in for
mathematical or attributable runtime evidence.
