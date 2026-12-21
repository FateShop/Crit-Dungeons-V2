# Fast dungeon route planning

The working target is roughly 500 ms to calculate a route when the needed terrain and room map are available. This is a performance target, not a universal deadline or an allowance to use unknown geometry. Teleport execution and server confirmations take additional time.

## What made it slow

The previous planner expanded a broad sampled block graph. Each expansion cast 2,048 sphere rays, 420 additional angle rays and hints for rooms/doors throughout the dungeon. A multi-room route could require millions of traces before finding a useful sequence of landings. Connectivity scores changed ordering, but did not supply saved edges or routes.

The inspected instance log included successful searches around 1.1–2.4 seconds, one taking 12.7 seconds / 30 million rays, and an incomplete search taking 30 seconds / 48 million rays. It also showed repeated searches canceled by local standing/crouching pose changes, followed by map travel trying another destination. These observations describe the old build, not measurements of the replacement in Hypixel.

The planner could also wait for unrelated terrain captures even after its source and destination were recorded.

## Current search (automatic broad fallback removed)

1. Copy NoammAddons 1.3.7 room identities, room tiles and door connections on the client thread. Background workers receive immutable records only.
2. Find the room sequence connecting source and destination. Other dungeon branches do not supply waypoints. A same-room request uses that room directly. If room identities/connections are unknown, try only a direct validated teleport; otherwise report the missing corridor instead of searching the dungeon globally. Doorway and internal room-strip positions are also resolved to adjacent rooms.
3. Resolve a small waypoint graph from recorded geometry: landing blocks on both sides of corridor doorways, a sparse grid inside each room, distinct floor levels, and spatially spread high-connectivity blocks. Door coordinates are not automatically considered valid landing blocks.
4. Search that graph with goal-directed ordering using room progress, distance and accumulated hops. This favors a quick usable route and does not promise the minimum number of teleports. Try the final goal first and validate every edge with the existing targeting/landing rules. A 24-sample quick test handles intermediate edges; the destination retains full visibility-budget testing. Range, collision, headroom and unknown-terrain checks remain in effect. Visible multi-room shortcuts can still be used.
5. Allow up to 250 ms for the initial corridor stage, then refine only that corridor if it fails. Refinement discovers outgoing landing witnesses from the current source using bounded sphere/angle rays plus room waypoint hints, retaining only corridor landings with spatial diversity. It reuses those witnesses directly and supplements them with at most 24 nearby/useful grid candidates, tested at up to 48 samples. It no longer compares every source against the entire dense grid. Progress is directed toward the next actual doorway, rather than toward a final goal behind an unrelated room wall. The shared automatic solver allowance is approximately 600 ms per destination, limited further by a smaller configured search budget. A timeout, cancellation, missing room map or exhausted waypoint set is logged explicitly. There is no automatic dungeon-wide outward-ray fallback, even when Search Budget is set to 30 seconds.
6. Map travel tries another nearby room landing immediately after a bounded corridor miss. It does not wait for unrelated background captures before that retry. Repeated failed attempts share about two seconds of planning/retry time and the existing eight-candidate ceiling. If no route is found, it stops with an incomplete-search explanation; it does not claim the room is unreachable. Terrain capture and execution have their own waits.

This constructs one complete route over the room corridor, rather than pausing to run a new solver after entering every room. It limits candidate blocks room by room while retaining direct visible skips. The connectivity score files still contain counts, not a persisted teleport adjacency graph. Outside dungeons, the sampled search is also bounded to about 600 ms and uses fewer sphere rays; this is not a dungeon fallback.

Source/destination terrain sections are prioritized in the capture queue. Once source and destination are known, search no longer waits for unrelated captures to finish. Unknown sections along the route still require mapping; a fast CPU search cannot recover geometry the client has never received.

Automatic map travel and Auto Clear mark their calculations for packet execution. Standing/crouching transitions do not cancel these plans, whose Etherwarp eye is modeled separately. Unsupported poses still stop them. Passive manual guidance still detects local eye-height changes, and execution retains its own preflight and server confirmations. Packet timing is unchanged.

## Measurement and verification

The dependency-free tests use a five-room zigzag corridor with four actual doorway crossings, solid intervening walls and collision/headroom validation. Before guided ordering, the waypoint search measured about 17 ms warm / 25,178 rays / 56 expansions. After guided ordering, a run measured **16 ms cold / 2 ms warm / 3,070 rays / 4 expansions**. The old outward search used about **2.89 million rays** and remained incomplete at its one-second benchmark allowance. The old graph is used only by the comparison harness, not as an automatic dungeon fallback. These are local fixture measurements; they do not measure total map-click latency or Hypixel execution. Warm means a warmed JVM, not a cached route.

Forty-three planner checks cover room sequence selection, reverse and same-room routes, direct and missing-map behavior, standing in a doorway, zero-hop arrival without a room map, distinct node-budget diagnostics, retracing every returned edge, the AOTE crouching-eye model, rejecting a closed doorway, cancellation, pose-transition handling, refinement with additional room waypoints around an obstruction, and a configured 30-second search budget remaining constrained by the bounded dungeon orchestrator. Existing core, map, travel, connectivity, overlay and Auto Clear checks also run in `gradlew.bat build --console=plain`.

The client log reports the chosen stage (`room-waypoints`, `room-refinement`, `direct`, or `room-incomplete`), total rays/expansions, each stage's outcome/waypoint count, and elapsed time since the calculation request. Preparation cancellation/budget exhaustion, search budget exhaustion and waypoint exhaustion are distinguishable. Map travel additionally reports elapsed time from its original request when a route becomes ready. Real dungeon logs are required to establish how often the 500 ms target is met.

The Mort hypothesis was checked against the failing runtime chronology: no teleport was attempted during the 30-second calculation; the following route completed server-confirmed teleports. Our runner sends `ServerboundUseItemPacket`, not an NPC-interaction packet. This identifies the broad search as the measured delay; it does not certify every possible Hypixel NPC interaction or model NPCs as solid blocks.

Changed code: `EtherwarpDungeonSearch.java`, `EtherwarpPortalPlanner.java`, `EtherwarpPathSearch.java`, `EtherwarpDungeonGraph.kt`, `EtherwarpPathFinder.kt`, `EtherwarpRules.java`, the map/Auto Clear call sites, and the executable regression harness. No upstream mod was modified or bundled again.

## Follow-up: off-grid route failures

The inspected failing runtime attempts exhausted the coarse graph, then spent about 443–450 ms on 1.34–1.44 million rays while dense refinement ran out of budget. The replacement refinement retains the corridor and time limits but discovers real off-grid supports and reuses ray witnesses. A dependency-free fixture deliberately places every intermediate support off both fixed grids: the coarse graph fails, while the adaptive refinement finds and retraces four hops, including with the crouching-eye model. One measured run used about 1 ms / 2,714 rays. This proves recovery on that fixture, not success on the unrecorded live room geometry.

## Dense-room detour refinement (November 8, 2026)

Dense refinement now retains all validated grid waypoints in the selected room corridor, including points near the room edges. It no longer reduces that grid to the 24 candidates closest to the goal: necessary side/backward moves remain eligible. Goal distance orders candidates but does not exclude detours. Repeated detailed goal probes are capped at 64 rays in the quick pass and 128 in refinement, within the existing request deadline. Ray-derived off-grid witnesses remain available for sparse support layouts (fewer than 24 grid nodes), preserving the island fixtures without paying for outward scans at every node in a dense room.

Auto Clear filters carpet blocks and carpet-covered supports before ranking destination candidates, so those cannot consume its four planning attempts. The shared landing validator remains the final check.

Verification: the JDK 25 wrapper build and all existing suites passed, including 50 room-corridor checks. A new dense 2x2-room fixture forces travel around the far end of a wall despite a nearby goal on its other side; the returned two-hop route has validated witnesses and reaches that goal. This synthetic fixture used 240346 rays and expanded 40 nodes. These are test results, not measured Hypixel timings or proof of a route through this user's captured room. Search remains bounded and may still report incomplete when sampled waypoints or loaded terrain are insufficient.

## Wide-waypoint expansion correction (November 10)

The live Blood-to-Stairs failure on build `1.0+eef2683a003d` spent approximately 600 ms per attempt, expanding only 13–20 sources against 260–904 waypoint candidates. Quick and refinement stages both exhausted their budgets. This was planning failure before teleport execution.

The room graph now yields after eight candidate checks so discovered promising waypoints can be explored sooner. Unchecked candidates are retained as resumable expansions with increasing deferral priority; they are not discarded. Ordinary exhaustive BFS keeps its original behavior. Search limits, geometry/ray checks, packet execution and saved connectivity values are unchanged.

A deterministic work-budget fixture reproduces the wide-expansion starvation: whole-list expansion reaches 100 checks without a route; sliced expansion finds the same valid two-edge route after nine checks. Tests also cover a necessary late candidate, cancellation, unchanged BFS behavior and actual reverse travel through the five-room geometry fixture. The full build/regression suite passed. This does not reproduce the exact live Stairs geometry or prove the live route succeeds; a game test is still required.
