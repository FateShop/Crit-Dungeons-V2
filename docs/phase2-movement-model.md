# Phase 2 movement model — blocked validation gate

Status: **BLOCKED; no finite-domain-rules certificate issued.**

Owner: `/root/impl_movement`, Plan 02-02 task 1, 2026-11-13 (America/New_York).

This is a technical gate report, not a completed movement implementation. Plan
02-02 task 1 explicitly requires stopping/reporting if the defined domain cannot
satisfy D-03 without sampled completeness. No candidate enumerator, complete
room graph, cache, movement action or optimality claim was added by this work.

## Evidence inspected

- Pinned public source commit `460cfaf5d8760fa1146f5d2433715b7eca9bf319`:
  [EtherwarpHelper.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/EtherwarpHelper.kt),
  [TeleportUtils.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/TeleportUtils.kt),
  [ScanUtils.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/dungeons/map/utils/ScanUtils.kt),
  and `RoomTile.kt` at the same commit.
- Exact installed intended dependency:
  `C:/Users/Michael/AppData/Roaming/PrismLauncher/instances/26.2/minecraft/mods/NoammAddons-1.3.5-26.2-cheat.jar`.
- Independently recomputed SHA256:
  `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
- JDK 25 `javap -p -c` inspected `EtherwarpHelper` and
  `ZeroPingCamera.doZeroPingEtherwarp`; `javap -p` inspected `TeleportUtils`,
  `UniqueRoom`, `RoomTile` and `com.github.noamm9.config.PogObject`.
  Archive/bytecode inspection did not execute the dependency.

## What is established

Noamm's ray traversal returns a block identity for a particular start/end ray.
Its hypothetical input position is a vector, and its traversal decision depends
on that position and direction. Enumerating possible target blocks therefore
does not, by itself, enumerate the rays that can reach each target.

The installed camera predicts a normal Etherwarp result at target block plus
`(0.5, 1.05, 0.5)`, with a vertical `2.05` offset for fences, walls and fence
gates. This establishes a client prediction rule, not a server acknowledgement
or a proof that every admissible later departure has those coordinates.
Surface settling, manual movement, walking/jumping, ordinary teleportation and
Wither Impact require explicit treatment in the shared five-method model.

Noamm supplies actual room tiles/identity, rotation, coordinate transforms and
world geometry. Those existing systems can be reused once the model boundary
and complete representative rules are established; a replacement scanner is
unnecessary.

## Why a center-only or sampled graph is insufficient

One ray to a block center cannot establish that no other ray reaches that
block. A simple horizontal voxel projection illustrates the distinction:
from `(x,z)=(0,0)`, put a blocking voxel at `[6,7) x [0,1)` and a target voxel
at `[10,11) x [1,2)`. The ray to target center `(10.5,1.5)` crosses the
blocker at `x=6`, where `z` is approximately `0.857`. A ray toward
`(10.01,1.99)` passes above that blocker (`z` approximately `1.193` at
`x=6`) and enters the target voxel. This is a geometric counterexample to
center-ray completeness, not a recorded Minecraft/server test.

Adding a fixed set of corners or sub-block samples does not prove that narrow
visibility intervals, boundary/tie cases, all support surfaces and all relevant
departure positions are represented. Nor does target reachability alone show
that representatives preserve the time/resource possibilities of walking,
jumping and the other teleport methods.

No complete finite representative partition with that preservation argument has
been established in this execution. This is a missing proof/design artifact;
it is not a proof that such a model is impossible. Exhausting a sampled graph
would certify only that sample and would fail the approved D-03/model gate.

## Required gate-closing work

1. Define complete room boundaries and all legal departure/landing/pose states,
   including support heights, non-center states and every permitted movement
   method. Treat unloaded or unmodeled relevant regions as unknown.
2. Establish a finite reduction or equivalent exact method that preserves
   relevant ray validity and modeled timing possibilities. Explain all ray
   direction classes, occlusion/boundary cases and state transitions. Merely
   choosing a coordinate resolution or relying on finite machine precision is
   not a practical completeness argument.
3. Implement the proven enumeration with cancellable bounded batches and
   immutable calculation inputs; test slab/non-center/rotation/boundary cases
   against independently enumerated small-domain oracles. Unknowns must prevent
   complete-room status. Do not introduce a fixed total search deadline.
4. Validate the narrow Noamm targeting bridge independently, as specified in
   `phase2-targeting-evidence.md`; establish attributable target-runtime landing
   and subsequent-departure evidence before physical movement admission.

Until this gate passes, the existing request remains truthful prerequisite
inspection. No finite-domain certificate or complete-room status is issued,
and dependent Crit movement stays blocked. Plan 02-02 task 1 is incomplete;
task 2 and its persistence/bridge implementation were not started. Independent
loadout Plan 02-03 can proceed because its dependency is Plan 02-01.

## Validation performed and limits

Read-only source, hash, ABI and method-body inspection only. No new production
code or test suite was created, so no RED/GREEN result is claimed for Plan
02-02. No target client launch, installation, server movement, runtime
comparison, model completeness proof or full-floor validation occurred here.
This documentation-only gate report requires no feature release or tag.

## Debug investigation: exact five-method boundary (2026-11-13)

Replacement implementation owner: `/root/impl_movement_debug`; independent
research owner: `/root/movement_research`. The research argument is in
[`phase2-movement-model-analysis.md`](phase2-movement-model-analysis.md).
The following additional exact-artifact inspection refines the blocker; it
does **not** close it. This update changes documentation only.

### Additional observations

The installed dependency hash was recomputed and still matches the hash above.
JDK 25 `javap -p -c` inspected `TeleportUtils`, `InstantTransmissionHelper` and
`ZeroPingCamera`. Pinned public
[TeleportUtils](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/TeleportUtils.kt)
and
[ZeroPingCamera](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/features/impl/misc/ZeroPingCamera.kt)
were also read at the pinned commit. No classes were executed.

| Exact inspected method | Finding | What this does not establish |
| --- | --- | --- |
| `TeleportUtils.getInfo`, offsets 103–228 | AOTV/AOTE selection depends on actual `tuned_transmission`, `ethermerge` and live shift-key state; the two teleport types differ. | A hypothetical action cannot inherit live input state accidentally; item range/type is not a complete transition or cost model. |
| `TeleportUtils.getInfo`, offsets 229–292; nested `Info` ABI | Scroll attributes select the Wither Impact prediction; `Info` contains distance and type only. | No elapsed-time, mana consumption, velocity, cooldown or authoritative acknowledgement contract follows from this object. |
| `InstantTransmissionHelper.predictTeleport`, offsets 634–674 and 1003–1033 | The returned **prediction** uses `floor(sample.x)+0.5`, integer vertical coordinates after its branch adjustments, and `floor(sample.z)+0.5`. | It would be incorrect to describe this helper's successful outputs as arbitrary continuous landing coordinates. The arbitrary input origin, subsequent walking/jumping and server settling still require treatment. |
| `InstantTransmissionHelper.predictTeleport`, offsets 205–220, 249–319 | Prediction uses a fixed eye offset and internal ray samples before collision/landing checks. | Those are existing Noamm algorithm semantics to reuse; their internal sample count is not a proof that Crit has covered all admissible input origins/directions. |
| `ZeroPingCamera.doZeroPingInstantTransmission`, offsets 20–124 | Last pending prediction, otherwise recorded server coordinates, supplies the helper origin. | Camera state is not an authoritative later departure; pure hypothetical queries must not inherit another operation's pending prediction. |
| `ZeroPingCamera.doZeroPingWitherImpact`, offsets 0–25 | A local elapsed-time check gates its camera prediction before delegating to the ordinary prediction helper. | The local camera interval is not a measured server cooldown or an approved packet frequency. |

These findings reduce one uncertainty: the **predicted** output alphabet for
all three teleport methods is amenable to a finite room-relative set when room
bounds and supported support states are fixed. They do not justify snapping
walking/jumping departures, the actual starting state or server corrections to
that set for free.

### Hypotheses tested

1. **Enumerating all teleport prediction destinations closes the five-method
   graph.** Rejected. Two distinct walking positions within the same collision
   and visibility region can have different remaining walk time to the same
   goal. For an unobstructed unit-speed line with goal at `x=2`, origins
   `x=1/4` and `x=3/4` have respective costs `7/4` and `5/4`, despite identical
   visibility/collision labels. Replacing both by one fixed position and fixed
   edge cost cannot preserve both. This is a mathematical model counterexample,
   not a measured Minecraft timing law. A cell retaining symbolic coordinates
   and cost functions is not refuted by it.
2. **Ordinary teleport camera outputs themselves force a continuous destination
   alphabet.** Rejected for the inspected predictor: its return path quantizes
   the predicted landing as described above. Actual server output and settling
   remain unobserved rather than assumed equal to that prediction.
3. **A finite visibility partition supplies a timing-preserving quotient.**
   Rejected as a general implication by the first counterexample. Every merge
   needs a cost/continuation preservation proof, or the exact remaining
   coordinates and state must stay in a symbolic relation.

### Concrete remaining definitions and closure work

This table identifies technical work, not a request to change product scope.
No permitted movement method may be removed to make the proof easier.

| Method/boundary | Missing complete contract | Next artifact/check required |
| --- | --- | --- |
| Walking | Full 26.2 position/velocity update, acceleration, friction, sprint/pose/input, collision/step/support and relevant capability state. | Audit exact vanilla/Noamm movement hooks and define immutable one-tick transition semantics; include arbitrary actual starting coordinates and all legal input choices. Prove any macro-edge reduction preserves the fastest allowed continuation. |
| Jumping | Takeoff state, airborne motion, clearance, landing and interactions with speed/status/collision, including useful partial jumps or teleport while airborne when permitted. | Extend the same transition semantics; explicitly classify supported and unknown mechanics. Compare slabs, edges, ceilings and nonzero incoming velocity against the intended runtime. |
| Etherwarp | All admissible crouched-origin/direction classes, original Noamm boundary/tie semantics, resource/sequence effects and actual landing/settling correspondence. | Establish the exact ray relation over the complete origin domain; validate the narrow Noamm bridge and first-use server observation separately. The existing 61-block cap stays binding. |
| Ordinary AOTV | Full input-origin/direction relation to the inspected canonical prediction, allowed item/input state, server correspondence and resource effects. | Reuse `InstantTransmissionHelper` through its exact supported API, prove complete input-domain coverage, and measure authoritative landing/settling. Do not copy its predictor. |
| Wither Impact | Same geometric input relation plus ability availability, actual cooldown/resource and admissible sequencing. | Reuse existing item/predictor logic; record current-operation server outcomes and timing. Do not promote the camera interval into a server rule. |
| Shared modeled time | A versioned cost function for movement, switch/aim/interactions, cooldown overlap, resource replenishment and progression; prediction context and calibration are explicit. | Define the model rather than invent measurements. Instant aim has no cosmetic delay. Cached sequencing must not receive mandatory per-hop waits. Identify any positive elapsed-time bound used by a terminating search proof. |
| Room completeness | A complete bounded relation for every allowed room departure, not just actions cheaper than the current task's incumbent. | Prove full directed connectivity coverage including boundary cases and incoming actual states. A task-specific bounded search cannot by itself issue D-03 complete-room status. |

The research document proposes exact symbolic transitions with a derived
cost bound as an alternative to fixed point representatives. It is conditional
on complete decidable dynamics/cost relations and an appropriate termination
argument. Those hypotheses have not been established for this five-method
runtime. In particular, a feasible route's upper cost bound limits **improving
routes**, not the whole-room relation demanded by D-03. Treating that conditional
theorem as an implemented enumerator would repeat the original gap.

The next implementation milestone is therefore the audited shared
state/transition/timing specification above, followed by an exact representation
whose coverage and termination are independently checked against that
specification. Client-side geometry capture, symbolic evaluation and physical
verification stay separate. Unknown regions or unsupported mechanics prevent
certification; cancellable bounded batches preserve responsiveness without a
fixed total search deadline.

**Outcome:** the completeness gap is more precisely localized and two
misleading shortcuts are eliminated, but it is **not resolved**. No practical
complete five-method enumerator or unconditional model proof was obtained.
Plan 02-02 remains incomplete, and no movement, onward-travel, cache-admission
or exact-optimality certificate is issued by this investigation. Existing
requirements and work are preserved.
