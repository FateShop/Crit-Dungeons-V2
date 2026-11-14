---
phase: 02-time-optimized-room-travel
plan: 02-01-FIX-01
type: bugfix
status: executing
depends_on: [02-01]
requirements: [MAP-03, TASK-01, TASK-02, TASK-03, TASK-05, TASK-07]
verification: human_needed
---

# Restore observable, safely fenced room selection

## Failure and evidence

User-reported authenticated F7 Alpha verification of `e46309f24ba9` FAILED:
room clicks stopped after popup reopen and still fail in a fresh run/restart.
This blocks Plan 02-03 observation. Required settings and installed hash are
confirmed. See `.planning/debug/map-room-selection.md` for independent native,
dependency and source investigation. Persistent root cause is initially unknown;
silent consumption of every rejection is a confirmed diagnostic defect.

Do not remove or bypass run/generation, current room/frame, ambiguity, GUI,
emergency/lifecycle or capability checks. No travel actuation or loadout
application is admitted. v0.1.0 source/tag/release/asset is immutable.

## Ownership

- Research: `/root/map_debug_research` with its read-only debugger investigator.
- Map implementation: `/root/impl_map_regression`, then replacement
  `/root/impl_map_regression_finish` after its usage limit, distinct from researchers,
  owns DungeonMapScreen.kt, NoammMapAdapter.kt, MapContract*.kt, map tests.
- Shared coordinator/integration: `/root` owns control/input integration only
  if needed, Gradle/test registration, scripts, manifests/releases and tracking.
- Every worker preserves unrelated config/untracked Phase 1 patterns and
  changes by other owners. Gradle/Git mutations serialized through `/root`.

## Task 1 — Discriminate the actual failing boundary

1. Inspect actual target state with a narrowly scoped developer probe if possible:
   attach only to the verified copied instance process, schedule all Minecraft/
   Noamm object reads on its client executor, capture only map/session/input
   diagnostics to an ignored build file; no commands/clicks/packets/selection,
   no class redefinition, no credentials or unrelated chat/inventory.
2. Map owner introduces typed failure reasons covering adapter/frame currentness,
   dispatch epoch/generation/stopped/view/modifiers/target ambiguity, and final
   enqueue rejection. Native screen uses this actual production decision path.
   Keep ordinary unsupported modifier/blank clicks non-actionable; meaningful
   rejections on room selection must show persistent compact corrective feedback.
3. Add bounded structured rejection evidence (branch plus context fields only),
   enough to diagnose a stale frame without unrelated private data. If runtime
   native delivery remains unproven, root supplies bounded raw/screen delivery
   counters through shared control, separate from actuation and input policy.
4. Capture meaningful production-backed RED tests before changing decisions.
   Document pending runtime causes honestly rather than claiming diagnostics
   alone repaired room selection.

## Task 2 — Repair the evidenced mechanism

Implement the smallest change supported by Task 1's real failing branch.
Document the causal path and why the fix retains every safety condition.
Test repeated popup open/close/reopen, distinct real-shape map observations,
fresh run/restart-shaped reset, resize/scaling, FIFO preservation and stopped
run/stale/unknown/ambiguous rejection. Keep the original failing regression
test as proof of RED -> GREEN; no surrogate fake dispatcher.

If target evidence is unavailable, prepare the diagnostic candidate and keep
this task incomplete awaiting its real trace. Do not fabricate a root cause.

## Task 3 — Verify and deliver the candidate

Run focused production-backed map/travel-request tests, loadout regression,
existing `all` suite, 26.2 build and fixture isolation on JDK25/exact Noamm.
Review source and build isolation independently. Record exact source/version/
JAR SHA256 and additions/changes/removals. A completed fix requires a new
semantic GitHub release; a candidate can be marked prerelease with live
retest explicitly pending. Never edit/reupload v0.1.0.

Prepare exact manual retest: queue room, close with popup binding (not Esc),
reopen and queue another, repeated fresh-run F7 Alpha cases, inspect reason
if rejected; confirm FIFO and no movement while gates missing. Only after
actual room selection succeeds may loadout observation resume. The observation
cases themselves remain unpassed until real evidence is supplied. Keep Phase 2
blocked on its separate movement/application gates; do not increment plans.

## Acceptance

- Actual cause evidenced and regression covered, or explicitly pending with a
  diagnostic candidate; those outcomes must not be conflated.
- Click rejection is observable and cannot enable effects or guess a room.
- Automated source/archive checks pass with attributable evidence.
- Live retest status and loadout observation remain separate and truthful.

## Execution checkpoint

The optional JDK attach probe failed with Premature EOF; the copied client's
JVM crashed in Attach Listener and no state report was obtained. Probe source
was removed. Do not retry that diagnostic path. Use normal bounded native/screen
logging in the candidate to collect the actual rejection branch.

Task 1 diagnostic code and meaningful RED -> GREEN tests are implemented.
Task 2 remains incomplete: the persistent Alpha cause is still unknown. The
candidate must not be described as restored selection or passed observation.
See `02-01-FIX-01-VERIFICATION.md` for build/retest evidence.
