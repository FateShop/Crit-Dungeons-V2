# Phase 2: Time-Optimized Room Travel - Context

**Gathered:** 2026-11-13
**Status:** Ready for planning

<domain>
## Phase Boundary

Deliver FIFO map-selected room travel minimizing modeled completion time across walking, jumping, Etherwarp, ordinary AOTV and Wither Impact, including required key-progression combat, normal door opening, confirmed Noamm loadout switches, verified movement caching and bounded recovery.

Phase 2 owns MAP-03, TASK-01, NAV-01–08, LOAD-01–04 and DIAG-01. Navigate to the fastest safely reachable interior position, not automatically room center or entrance. Whole-room clear policy, secret collection, Blood Camp and complete automatic runs remain in their assigned later phases. Phase 2 supplies the movement, loadout and progression-combat services they reuse. Boss combat remains excluded.

Phase 1 implementation/release was delivered, but authentic UI/dungeon acceptance remains pending according to STATE.md. This discussion establishes decisions, not live verification or completed Phase 2 implementation.
</domain>

<decisions>
## Implementation Decisions

### Complete room connectivity and persistent learning

- **D-01:** Explore automatically as needed when intervening geometry is unavailable. Use validated movement to acquire missing data and update the graph; do not invent unknown connectivity.
- **D-02:** Cache each room's teleportable landing positions and their actual outgoing Etherwarp connections. A position's connectivity score is the number of other teleportable positions it can directly reach. This is a summary heat map; retain the actual adjacency and timing/targeting data needed for route search. A high score alone does not identify the fastest route.
- **D-03:** Complete the entire room's geometric connectivity map before onward travel through it: calculate the connections for every teleportable position in the defined room model, rather than computing only the current route's local subset. Encountering an incomplete cache automatically triggers missing-geometry collection and completion, then travel continues.
- **D-04:** Geometric completeness and physical verification are separate. Calculate all geometric connections first; physically verify connections when a route first uses them. Distinguish unknown, geometrically valid, physically verified and failed connections. A failed transition updates the graph and requires replanning; do not cache it as verified.
- **D-05:** Prioritize thorough initial mapping and persistent reuse over initial-trip speed. Investigate potentially faster alternatives rather than avoiding them because mapping takes time. Do not impose a short mapping/search cutoff merely to finish the first trip sooner. Responsiveness, visible progress and Esc cancellation remain mandatory.
- **D-06:** Investigate newly discoverable shortcuts immediately, even on later trips and even if the current trip becomes slower. Persist resulting connectivity and timing information to improve future travel.
- **D-07:** The user intends to test thoroughly on the Alpha server to acquire room data. Persist reusable room-relative data with identity/orientation and relevant validity context. Planned testing is not completed evidence; Alpha observations do not prove future acceptance or unchanged mechanics on other servers. Preserve the approved invalidation/revalidation requirements.

### Speed and movement feel

- **D-08:** Apply instant aim changes, with no added smoothing delay. This explicit selection refines earlier natural-movement wording for aiming; do not add cosmetic rotation delays to imitate a player.
- **D-09:** During verified cached Etherwarp sequences, have the camera follow each hop immediately through compatible Noamm ZeroPingCamera behavior. Monitor actual server state and corrections. This preference does not establish that the exact dependency bridge or sequencing has already been validated.
- **D-10:** Walking and jumping follow the fastest valid path, jumping when useful, without decorative movement or pauses. Safe geometry, action sequencing, cooldowns and failure detection still apply. Verified cached routes omit mandatory individual arrival waits, not all execution constraints.

### Loadouts during travel

- **D-11:** Switch to a required encounter loadout at the last safe point before combat, keeping the current loadout during approach. Confirm actual application before engaging. Existing LCM for miniboss/designated encounters and RCM for normal mobs remain binding.
- **D-12:** Return to RCM after an encounter as the default between encounters, confirming application before continuing. Avoid a redundant switch if RCM is already applied. Later required switches occur at the last safe point before the next encounter.
- **D-13:** Preserve Noamm `/loadout` reuse, player-configured LCM/RCM slots 1–9, reliable item identity detection and fatal missing-resource/rejected-loadout behavior. Menu closure alone cannot establish application. These are carried-forward requirements, not new independently implemented systems.

### Recovery, logging and feedback

- **D-14:** Stop after **three failed recovery attempts without progress**. Detect a failure, inspect actual state and recalculate before retrying. Preserve remaining work during recovery; on terminal failure use the existing fatal-stop policy. Mapping/calculation time does not count as a failed recovery attempt.
- **D-15:** Log **every execution failure**, including failures successfully recovered from, with sufficient actual-state, route/action and response evidence to support later fixes. Terminal unreachable objectives additionally receive the full required investigation report. This is not terminal-only logging.
- **D-16:** Show a compact gameplay HUD containing active destination, current activity and queue count. Put detailed mapping/connectivity and physical-verification progress in the map popup. Preserve visible distinctions between learning/calculation, verification and execution without implying proof or verification that has not occurred.
- **D-17:** Retain silent ordinary manual-input/GUI pause and resume. Required dependency and fatal-error explanations use existing Noamm notifications. Logging every failure does not itself request a toast for every failure.

### Existing control and ownership decisions

- **D-18 (amended by D-22, 2026-11-15):** Carry forward Phase1 controls under D-15: any-GUI Escape preserves route work during normal dismissal; no-GUI fresh Escape stops only an actual active route job, including calculation/pause. Fatal stops remain independent. GUI/manual/death pauses, actual-state revalidation, same-run stopped latch, enabled-setting preservation and terminal lifecycle clearing remain authoritative. Only the approved required-loadout operation may close a conflicting GUI.
- **D-19:** Clicking rooms queues tasks FIFO without replacing active work or closing the popup. The popup remains subject to the established GUI pause rule. An entire automatic run can reserve its place ahead of manual tasks; boss entry clears them all.
- **D-20:** Keep distinct movement and loadout implementation owners, each separate from its researcher, and the existing coordinator owner for shared contracts. Record identities and file ownership before implementation. No historical custom project inspection/reuse is authorized.

- **D-21 (superseded by D-22):** Historical popup-only amendment in quick261115-3in/build208fe65843a5; it does not match the subsequent any-GUI/active-route-only request and is not evidence of that request passing.

- **D-22 (superseding 2026-11-15 user amendment):** Follow Phase1 D-15. Escape with any actual GUI open preserves active/FIFO route work and allows normal GUI dismissal. No-GUI fresh Escape stops/clears only the actual active route job; calculating/temporarily paused map-selected routes explicitly count. Infer active routing from the coordinator's real head task classification, not settings, pending queue, task-ID spelling or effect token. Default other tasks to non-route. Preserve held-key identity across dismissal and route activation, native-window filtering, stopped/fatal non-rearm, every pause/lease/revalidation/capability and lifecycle gate. New gui-escape candidate and manual cases are pending acceptance in quick261115-4f7; no Phase2 advance or loadout PASS.

### Agent's discretion and research obligations

- Choose storage structures, efficient complete-graph construction/search methods, cache serialization and compact HUD dimensions using applicable Noamm systems. No new optimizer dependency was selected in this discussion.
- Define the finite landing-position/model boundary explicitly, including room transforms, crouched-eye targeting, slabs/valid surfaces and the 61-block limit. Do not silently sample away valid candidates and call the room complete. Unknown relevant connections stay unknown. Exact secret proof and full doorway-pair modeling remain Phase 4 obligations; Phase 2 data must support them.
- Research hypothetical-position targeting versus live crouch/ZeroPingCamera behavior, timing calibration, server observations, packet sequencing, cache compatibility and authoritative loadout acknowledgements against pinned source and the exact installed cheat artifact. Product choices above do not resolve technical feasibility by assumption.
- Define observable meaningful progress and failure accounting so a successful unrelated action or recalculation alone cannot enable an endless no-progress recovery loop. Keep the approved three-attempt limit.
- Choose log format/location and routine diagnostic presentation; preserve every execution failure and the complete terminal-report fields specified in the inputs. All new settings belong under Crit Addons.
</decisions>

<canonical_refs>
## Canonical References

Downstream researchers, planners and implementers must read the relevant owning contracts below.

### Approved scope and decisions

- `AGENTS.md` — mandatory Noamm reuse, isolated ownership, historical-project boundary and release rules.
- `.planning/PROJECT.md` — full product scope and technical feasibility gates.
- `.planning/REQUIREMENTS.md` — 53 binding requirements; Phase 2 IDs and acceptance constraints.
- `.planning/ROADMAP.md` — approved Vertical MVP boundary, Phase 2 success criteria and gates.
- `.planning/STATE.md` — current delivery/verification limits and coordinator ownership.
- `.planning/inputs/01-development-requirements.md` — original navigation, equipment, queue and failure requirements.
- `.planning/inputs/02-additional-requirements.md` — all permitted movement methods, 61-block crouched Etherwarp, packet/cached execution and time optimization.
- `.planning/inputs/03-execution-requirements.md` — missing resources, loadout/GUI rules, full unreachable-objective report fields and lifecycle behavior.
- `.planning/phases/01-live-map-and-safe-task-control/01-CONTEXT.md` — locked control, pause, restart and popup decisions.

### Reuse evidence and integration

- `.planning/research/FEATURES.md` — exact-dependency reuse inventory and partial Noamm functionality.
- `.planning/research/ARCHITECTURE.md` — proposed shared movement, coordinator and consumer contracts.
- `.planning/research/PITFALLS.md` — hypothetical-origin targeting, incomplete graphs, cache validity and sequencing hazards.
- `.planning/research/STACK.md` — pinned Noamm 1.3.5 source commit, exact installed 26.2 cheat artifact and JDK/build target.
- `src/main/kotlin/com/github/noamm9/untitled/crit/control/TaskContract.kt` — active-task preservation, cancellation and revalidation interface.
- `src/main/kotlin/com/github/noamm9/untitled/crit/control/SessionCoordinator.kt` — existing FIFO, run/generation fencing, resource leases, pause and required-loadout GUI exception.
- `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/MapContract.kt` — popup toggling, prerequisites and availability behavior.
- `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/DungeonMapScreen.kt` — current map presentation and unimplemented room-action entry point.

No additional external specification was introduced during this discussion. Use the pinned intended dependency; historical custom projects remain prohibited.
</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets

- Noamm EtherwarpHelper, TeleportUtils, PlayerUtils and ZeroPingCamera are existing targeting/movement integration candidates identified in the dependency research. Recheck exact APIs before implementation, especially hypothetical origins and crouched eye height.
- Noamm LoadoutKeybinds, its existing selection operation and command/GUI utilities supply the required loadout workflow. Actual application confirmation remains a research/validation gate.
- Noamm room/scanner transforms, key/door state, required-enemy tracking, item identifiers, NotificationManager and PogObject should supply existing data, notifications and persistence wherever applicable.

### Established Patterns

- SessionCoordinator already queues TaskContract instances FIFO, checks run identity and cancellation generation, arbitrates resource ownership, preserves paused work and requires fresh actual-state revalidation.
- The coordinator has a narrow required-loadout screen-closing exception. Extend it through its owner rather than adding independent GUI/input control.
- DungeonMapScreen currently consumes clicks and says room actions are unavailable. Phase 2 must connect room hit-testing and navigation dispatch to the existing map and coordinator; later action types remain unavailable until implemented.

### Integration Points

- Movement, progression combat and loadout consumers share coordinator ownership of movement, rotation, hotbar, GUI and combat resources. Worker calculations use immutable snapshots; world/network effects obey client-thread constraints and cancellation fencing.
- Persist reusable room graphs independently of ephemeral per-run task queues. Cached connectivity counts, modeled edges and verified execution evidence are separate concepts.
- Returning from exploration, manual movement or revival must replan from actual position; the initially clicked safe-room destination is selected by modeled time from the applicable current state.
</code_context>

<specifics>
## Specific Ideas

The user's requested connectivity heat map assigns each teleportable position a score counting directly reachable teleportable positions. Cache the full connections supporting that score, not just a scalar ranking.

The user plans thorough Alpha testing: "i dont really care how fast the first time arround is if it ultimately makes it faster moving forward". Thorough initial mapping and immediate investigation of newly available shortcuts are intentional learning costs, not permission for execution failures or indefinite unresponsive calculation.
</specifics>

<deferred>
## Deferred Ideas

No new capability was deferred. Exact secret proof/doorway-pair coverage, Blood GUI/deadline and visibility feasibility, and Auto Clear post-camp behavior remain the existing later-phase gates. This discussion does not resolve or weaken them.
</deferred>

---
*Phase: 02-time-optimized-room-travel*
*Context gathered: 2026-11-13*
