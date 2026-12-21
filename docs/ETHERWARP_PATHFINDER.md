# Etherwarp Path Finder

## Post-acknowledgement latency correction (November 10)

Live Grand Library door logs showed only the first of two predicted hops confirmed. Its feet subsequently settled 0.55 blocks lower, making the following predicted ray unreliable. Automatic preflight now refuses partial-height intermediate supports and uses confirmed execution instead. A rejected batch disables automatic prediction for that connection. After an automatic timeout, remaining steps are rechecked from the actual position rather than forcing the parent controller through its retry delay.

Confirmed chaining advances in the main-thread position packet Post event, after vanilla queues the teleport acknowledgement, without waiting for another client tick. Initial preparation is 50 ms (formerly 150 ms); subsequent confirmed hops have no added preparation timer. The menu-after-teleport guard is 50 ms (formerly 250 ms). Automatic Etherwarp and Wither Impact movement use the existing urgent burst allowance; the 50 addon packets/second and 5 normal / 8 urgent total packets/100 ms caps are unchanged. Server response, world safety checks, and full packet windows can still delay actions.

Verification: full build passed, including 100 core checks, randomized graph comparisons, partial-height chain rejection, acknowledgement ordering policy, preparation timing, and existing burst-limit checks. This is local regression evidence, not proof of live Hypixel acceptance or a guaranteed 50 ms end-to-end hop time.

## Automatic same-tick chains (November 10 update)

Automatic multi-hop movement now uses the existing predictive chain runner when Speculative Chaining is enabled and NoRotate has no conflicting ownership. The complete chain is preflight-validated first. Consecutive admitted uses are sent in the same client tick, without waiting for each intermediate server acknowledgement. The predictive window supports up to sixteen pending hops instead of four. Initial sneak preparation remains separate from the inter-hop loop.

The existing 50-addon-packets/second and 5 normal / 8 urgent total-packets/100ms policy remains. Chain uses are urgent; actual preparation/legacy-look costs are included. These limits can split a long chain into batches, so this is not an unconditional promise that any number of hops will fit one tick. Completion is reported only after server confirmations. A prediction mismatch stops and resynchronizes. An automatic prediction timeout disables batching for the current connection and resumes the remaining route through actual-position validation and confirmed execution; no blind packet replay is performed. Combat pause prevents further unsent hops, then hands control back after the outstanding batch confirms.

Single-hop automatic movement and the explicit `/crit etherwarp run confirmed` / Run confirmed button retain their confirmed execution. If automatic chain preflight cannot validate every hop, it falls back to confirmed execution instead of breaking the room-clearing controller. NoRotate conflicts and disabling Speculative Chaining also retain confirmed execution.

Verification: the full build/regression harnesses pass, including a five-hop batch queued at one timestamp with no intermediate acknowledgement, retained burst-cap enforcement, ordered confirmation, mismatch/timeout cleanup, and automatic-mode selection. This verifies local scheduling and bookkeeping; it is separate from live server acceptance.

## Automatic execution geometry (November 8 update)

Automatic routes use the pinned Noamm helper's whole-cell targeting and rounded block-top landing model, even when experimental Shape Targeting or Surface Landing preview settings are enabled. This prevents repeated unsent-hop rejection when a preview ray passes through the empty part of a stair/fence cell that the live helper treats as blocking. A manually calculated experimental route must be recalculated with execution geometry before running. This does not change the saved preview settings or establish server equivalence.

All carpet blocks, including moss carpets, are excluded as landing targets. Supports with carpet in the cell immediately above are excluded too. The exclusion is checked by the shared landing validator and included in connectivity fingerprints, so stale saved scans cannot bypass it. This keeps the strict server landing-confirmation tolerance; unconfirmed teleports are not blindly retried.

**Current dungeon search:** bounded, goal-directed room waypoints followed by corridor-only refinement; no automatic global fallback and no minimum-hop guarantee. Older BFS/performance sections below describe the earlier broad planner. See [the current performance guide](FAST_DUNGEON_PATHFINDING.md).

Implemented for CritsAddonsV2 using NoammAddons **1.3.7-26.2-cheat**, Minecraft **26.2**, Fabric and Mojang names. The template identity (`untitled`, `Untitled-1.0.jar`, `UNTITLED`) is preserved.

## What works and what is not proven

### Execution preflight correction (November 5)

The speculative runner previously discarded saved planner witnesses and searched again with a hardcoded 24-ray budget. A regression fixture demonstrates a narrow opening that planning resolves but this smaller execution search misses. Execution now retraces the original rotation, re-aims at the saved hit point (including a small interior inset), then uses the configured planning visibility budget if another aim is necessary. It still validates from each predicted landing plus the observed 0.05 vertical server offset, checks landing clearance, and refuses obstructed/unknown chains before sending uses. Confirmed execution uses the same witness-first reacquisition. Older 24-ray execution notes below describe the superseded implementation; packet batch capacity, preparation timing, and inter-hop timing are unchanged.

The inspected live log also contains a different run where only the first of two speculative uses received a landing confirmation. The preflight correction is not evidence that this separate server-acceptance issue is solved; confirmation timeout still stops without resending.

### Persistent terrain and long-distance routes (current)

Planning uses a stable immutable snapshot and **does not restart when the global terrain revision changes**. The earlier automatic-retry/debounce mechanism was removed because it caused repeated restarts and chat messages. Same-block state changes with identical collision/outline shapes remain ignored.

`EtherwarpRouteGuard` tracks immutable section identities along each planned aiming segment (conservatively expanded by one block) and destination support/headroom. Unrelated section updates and cache evictions do not invalidate the route. If these dependencies changed before publication, the proposed hops are re-traced and their landing clearance checked against a fresh snapshot on the worker; a second dependency comparison prevents publishing a result that changed during validation. Relevant changes to an already published route stop guidance/execution with one explicit recalculation message; there is no automatic restart loop. Unknown/missing replacement sections are rejected conservatively. This validates route legality under the modeled rules, not optimality on the updated graph. Tests cover unrelated invalidation/eviction, relevant support obstruction, and equivalent-geometry recapture.

The feature now incrementally records loaded terrain into immutable 16×16×16 sections while enabled. Previously recorded sections remain available when their chunks unload. A route snapshot is a sparse copy of the section index, sharing immutable geometry; its bounding box can span distant rooms without allocating an air-filled dense box between them. Missing sections remain UNKNOWN. The former 64/128-block local snapshot cutoff no longer limits the entire route; the 61-block per-teleport cap remains unchanged.

Enable the feature before exploring. Let rooms load as you visit them, select a destination (explicit coordinates can refer to recorded unloaded terrain), then move away and calculate. `/crit etherwarp map` reports recorded sections, pending capture work and whether the selected target is known. Calculation requests additional currently loaded sections around source and destination, waiting up to 15 seconds before searching known terrain or reporting an unknown endpoint. No terrain is downloaded or fabricated for unvisited rooms.

The mapper spends about 3 ms per client tick, with at most six section jobs per tick. The existing horizontal/vertical radius settings now control the local recording window in chunk/section increments, rather than the full route bounds. Recording history is bounded to 4096 sections (16,777,216 cell indices, approximately 32 MiB plus palettes and object overhead), evicting oldest sections when full. Chunk identity tracking uses weak references so it does not keep unloaded Minecraft chunks alive. History is session-only; disabling, disconnecting, changing worlds or receiving NoammAddons' `DungeonEvent.RunStartedEvent` resets it. Explicit route `clear` retains recorded geometry.

Block changes invalidate the changed section and neighboring sections where context-dependent shapes can change. Reloaded/replaced chunks discard old geometry before recapture. Such changes conservatively invalidate active searches/routes. Changes in an unloaded area cannot be observed until it reloads, so historical geometry is not guaranteed current; routes remain UNVERIFIED. Automatic execution additionally requires the next aiming corridor to be currently loaded. A long route may be planned from history, but an unloaded immediate hop is refused.

Automated checks cover sparse gaps remaining unknown, immutable worker snapshots, invalidation/reset, bounded eviction, and a multi-hop route over 190 blocks across recorded sections. Live dungeon traversal and reset detection still require manual verification. This section supersedes earlier descriptions of local-only dense snapshots.

### Current dungeon performance implementation

The current follow-up distinguishes sampled-graph exhaustion from a deadline/work interruption in chat. Exhaustion reports outward rays that encountered unloaded cells or left snapshot bounds; these are diagnostic encounters, not counts of unique chunks or proof that an unknown region is necessary for a route. Increasing time is no longer suggested for an exhausted graph. Door hints additionally probe interior points of NoammAddons' actual doorway AABBs. AOTE/AOTV planning uses the crouching eye height independently from the captured local eye-height baseline, matching packet execution. On execution, a failed stored aiming point gets a bounded 24-ray actual-eye reacquisition attempt, accommodating small server landing offsets. One live log confirmed a first hop with a +0.05 vertical landing offset; this does not certify full routes or all server mechanics.

The runtime now uses `EtherwarpRayGraph` in place of the two-pass all-landing-block graph described in the original architecture below. It tries the goal directly, then discovers intermediate destinations by tracing 2048 uniform sphere directions plus 420 corridor/elevation directions per expansion. The first selectable, valid landing block becomes an edge with its actual float-rotation ray as the witness. Duplicate hits are combined. Detailed face/boundary/subdivision targeting is reserved for the goal; it is no longer run thousands of times on every hidden floor block. `Aim Samples Per Edge` now controls that goal refinement. Intermediate directions are finite, so missed narrow intermediate targets remain a limitation.

NoammAddons 1.3.7's `DungeonScanner.dungeonList` and its `RoomTile`/`DoorTile` coordinates provide extra aiming hints at source/goal elevations. These are copied on the client thread into plain coordinates before background work. Hints are never treated as terrain or automatically valid landings. The original `ScanUtils`/`UniqueRoom` code was reviewed; room identity and rotation can support a future persistent room-template graph, but that graph is not implemented here. Existing Etherwarp passability, collision, events, packet APIs and world rendering continue to be reused.

Completed snapshots are reused for a new target/recalculation when source and destination/headroom remain within the captured region and chunk identities remain unchanged. Block/world changes still conservatively discard the whole cached snapshot; per-section incremental recapture is future work. Disabling, explicit `clear`, and world changes also discard it. The ray graph caches up to 128 source neighborhoods within a search, avoiding repeated discovery for identical source positions. Graph results are not persisted across searches yet. All computation remains on the CPU, with one background search worker; GPU compute, multiple search workers and A* are not part of this implementation.

Search logs now report measured search milliseconds, all discovery plus goal-refinement rays, expanded nodes and status. Snapshot capture time is separate from the search deadline. A dependency-free synthetic dense-room/wall benchmark compares one expansion against the old graph with only a 24-ray per-target budget. One run measured old 37141 rays/27 ms versus outward 2492 rays/1 ms (about 15 times fewer rays). Timings are machine/JIT dependent and this is not evidence of live Hypixel latency or equivalent completeness. The suite also tests multi-hop hints, witness retracing, cache reuse, cancellation, and narrow-goal targeting. The legacy graph remains available for tests/comparison.

**Sampling changes the searched graph:** BFS still minimizes hop count in that graph, but outward sampling may omit intermediate edges that the old detailed validator could find. Every nonzero route remains UNVERIFIED, and an exhausted search remains SEARCH_INCOMPLETE. No global minimum or impossibility proof is implied. The old two-pass performance description below is historical and superseded by this section.

The feature computes minimum-hop routes in its **discovered, directed teleport graph** using BFS. Every edge costs one teleport; Euclidean distance is only a range-pruning condition. Each route step contains its destination block, selected ray hit point, float-precision Minecraft yaw/pitch, predicted landing feet position, and original source eye position.

**A nonzero route is not a certified global minimum on Hypixel.** Finite visibility tests can miss an edge; the captured world is bounded and may be partially unloaded; server mechanics are not independently verified. Such routes are always `ROUTE_FOUND_UNVERIFIED`. Failure to find a route is `SEARCH_INCOMPLETE`, never proof of impossibility. This implementation deliberately does not include a complete angular-arrangement visibility solver.

`OPTIMAL_PROVEN` in the live feature is restricted to already standing at the destination (within 0.05 blocks of the predicted feet position, zero teleports). The generic search also supports `OPTIMAL_PROVEN` and `NO_ROUTE_PROVEN` for explicitly certified graph providers; tests use this facility with complete synthetic graphs. The runtime snapshot provider **always returns uncertified**.

## Use in game

1. Install the runtime addon JAR alongside the exact NoammAddons JAR and Fabric dependencies. Use Minecraft 26.2 and Java 25.
2. Open `/na`, select **UNTITLED**, and enable **Etherwarp Path Finder**.
3. Hold an Etherwarp-capable AOTE/AOTV or Etherwarp Conduit. The held item's available range is read through upstream `EtherwarpHelper` and capped by the configured maximum and 61.
4. Adopt the pose you will use for Etherwarp (normally crouching for AOTE/AOTV). Select a block and calculate while stationary. Keep the same pose during guidance; changing eye height invalidates the route.
5. Use `/crit etherwarp target` to select the crosshair block, or `/crit etherwarp target 125 72 430` to enter the **support block** coordinates.
6. Run `/crit etherwarp calculate`. Snapshot capture progresses over multiple client ticks, followed by background BFS. Remain stationary until it finishes.
7. The next block is green, future steps use the configured color, and the final block is purple. Numbers show teleport order. A yellow marker shows the next aiming point. Lines use upstream camera-relative rendering.
8. Aim and teleport manually. The HUD updates its angles from your live eye position and advances when an expected arrival is detected. `/na hud` moves/scales the HUD.

| Command | Action |
| --- | --- |
| `/crit` | Command usage |
| `/crit etherwarp target` | Set crosshair block |
| `/crit etherwarp target <x> <y> <z>` | Set explicit support block |
| `/crit etherwarp calculate` | Capture and search from current position |
| `/crit etherwarp recalculate` | Cancel old work and calculate again |
| `/crit etherwarp clear` | Cancel work and remove all route data/visuals, retaining the target |
| `/crit etherwarp route` | Print all steps, full coordinates, yaw/pitch, and uncertainty |

No commands existed in the template; `/crit` is a new client command root. Normal calculation/guidance sends no movement or item-use actions. The explicit `/crit etherwarp run` command now opts into automatic packet execution, described below. It does not authenticate to a server or independently verify exact mana/soulflow costs.

### Explicit packet execution

### Packet traffic diagnostics

Unsent-hop recovery follow-up: `Next target not selectable from the actual sneak eye` now exposes a typed recoverable state only when the confirmed runner is READY/PREPARING, before sending the failing hop. Parent controllers can abandon that candidate and calculate a new path from the current confirmed position within their existing retry bounds. Recovery never skips ray validation, forces the blocked use, or resends an uncertain teleport. The regression harness checks that pending, timeout, idle and acknowledgement-transition states cannot authorize this recovery. The observed Layers run also received a packet-rate kick with no door click; the timeline does not establish its private server trigger. Miniboss Impact movement was removed to reduce repeated transport/weapon churn while preserving ordinary-mob Impact movement.

Queued-traffic follow-up: the budget now includes packets already scheduled for the network thread, not only completed channel writes. The pinned `Connection.sendPacket` hook records a queue event after cancellable HEAD listeners and before the first `Channel.eventLoop()` call; `doSendPacket` transfers that same packet identity from queued to written accounting. It does not count the queue and write twice, suppress mandatory packets, or change the configured 60/second and 8/100 ms targets. New connections reset pending identities. This closes a local accounting gap; it does not establish the server's private limit or prove that queued bursts caused a particular kick.

At a rate-limit warning, `[Crits Packet Timeline]` now records the preceding two seconds of QUEUE/WRITE timestamps, packet classes and observed source labels. Storage is bounded to 1,024 metadata events; no payloads are recorded. Duplicate warning/lobby messages within two seconds share one incident report. Door clicks reserve their actual planned cost only after a reachable hit is found, including a slot switch if needed. A budget wait remains a wait rather than an unreachable-door result; ordinary approach planning does not reserve unused click traffic. Rotation packets are omitted if the camera already matches the door aim. The one-click/open-confirmation/no-spam behavior is retained.

Mage-room search exception follow-up: adaptive outgoing rays can see supported blocks outside the mapped room corridor. Their room lookup returns null; passing that null to an immutable corridor list's `contains`/`indexOf` threw a message-less `NullPointerException`, displayed as `Search failed: null`. Both lookups now handle an unmapped room explicitly. A regression fixture reproduced the original exception before the fix and verifies that refinement still finds the valid in-room route while excluding the outside support. Search exceptions now log their full stack and show the exception class if its message is empty. Auto Clear treats a finished search with no route as a failed landing candidate and advances within its existing four-candidate bound, rather than waiting in its planning display.

Confirmed/speculative Etherwarp now shares an adaptive traffic budget with Auto Clear and Blood door interactions. It observes all current-connection channel writes, uses local headroom targets of 60 writes/second and 8/100 ms (no ten-second cap) plus 250 ms estimated-action reservations, and defers an unsent action when headroom is insufficient. These are conservative local settings, not verified Hypixel limits. Consecutive no-op preparations retain the existing sneak hold without reserving traffic that will not be sent. Landing timeouts start only when an item use is actually sent; mandatory replies, ordinary client movement and cleanup are never suppressed. See `DUNGEON_AUTO_CLEAR.md` for positioning/weapon reductions and verification limits. This adaptive wait supersedes any earlier claim of unconditional next-tick sends after acknowledgement.

Prepared-aim follow-up: before each confirmed-mode use, revalidate the saved witness from the actual eye and send that same validated rotation. Preserve the original direction before trying alternative points; recomputing yaw/pitch from a rounded boundary hit can lose a narrow valid ray. Previously a corrected current-eye aim could be discarded in favor of the older prepared rotation, stopping Auto Clear with `Prepared aim is no longer valid` after two successful hops in Pit. The sender hold is now refreshed only after the shared budget authorizes the complete use/refresh cost. Real player movement, unknown terrain and newly blocked rays still stop execution; no invalid use is sent to bypass the check. Regression fixtures cover a deferred stale aim, repeated small eye-height changes through a narrow opening, and a new obstruction during a wait. Live dungeon execution still needs verification.

Landing-settlement follow-up: the old 0.05-block Euclidean preparation check also rejected normal vertical movement while a use waited for headroom. Red Blue logs show a confirmed Y=70.05 landing settling to Y=69.0625 on partial-block terrain. Unsent preparation now permits up to 1.05 blocks downward or 0.05 upward with at most 0.05 horizontal drift, using a small floating-point tolerance. This is only permission to revalidate: the actual-eye ray, target landing, loaded terrain, manual-input checks and traffic budget still must pass before sending. Larger falls, sideways displacement, upward jumps/knockback and unknown positions still stop, with the prepared/current eye positions logged. Regression checks include the observed partial-block descent, the exact floating-point boundary, forbidden displacement and a new wall after settling.

Current sender transport defaults to **Legacy Rotation Packets = off**. It supplies yaw/pitch in each `ServerboundUseItemPacket`, uses vanilla sequence/slot synchronization and necessary sneak input, and does not synthesize separate rotation packets or rewrite ordinary outgoing movement rotations. Vanilla Minecraft 26.2's `handleUseItem` bytecode consumes the packet rotation before calling item use. Compatibility with Hypixel's protocol translation still requires a live test; enable the legacy fallback if needed. This reduces avoidable traffic without changing run timing, but does not guarantee removal of the observed server kick. Keepalive/pong/tick-end traffic remains untouched.

Live route invalidation now pauses new sends and prioritizes dirty section recapture instead of immediately cancelling on section identity changes. The remaining, not already completed, hops are validated asynchronously. Unrelated geometry changes within the same section may therefore pass validation and resume. Missing required sections wait up to five seconds; actual ray/clearance obstruction or unavailable terrain stops explicitly. Already submitted speculative uses cannot be recalled. Queue acknowledgements continue to be handled during the validation pause.

Each explicit run automatically captures a baseline of up to five preceding seconds, run totals, and ten seconds of post-run traffic. `/crit etherwarp packets` writes a manual summary to the instance's `logs/latest.log`. Automatic reports use the `[Crits Packet Diagnostics]` prefix and appear once per second; there is no per-packet chat spam. Use `/crit etherwarp run confirmed` for the initial comparison so speculative mode is not another changing variable. Stand idle for five seconds beforehand, run once, and leave the client open for at least ten seconds afterward (or after a lobby kick) so the post-run report can finish.

Instrumentation counts main-client-connection `sendPacket` entry attempts separately from `doSendPacket` tail channel-write submissions, after upstream cancellable send hooks. Thus a cancelled-and-replaced rotation need not count as two writes. A write submission is not proof of successful encoding, network delivery or server acceptance. Attempts and writes can also fall in different time windows because of asynchronous queuing; their difference alone does not prove duplicates. Attribution to a particular mod is not inferred from packet classes. Counts include all traffic on the current game connection, allowing comparison with the runner's existing per-use sequence logs.

Reports contain selected run mode, elapsed run milliseconds, per-type baseline/run/post counts, recent one-second counts, and peak total count per 100 ms bucket in the retained window. Buckets have 100 ms boundary granularity and retain twenty seconds; cumulative run/post totals survive longer runs. Counter access is synchronized for network/client threads. A separate upstream-discovered `ISelfInit` observer keeps reporting after the feature stops or is disabled. No packet payloads, chat content, credentials, coordinates or server addresses are recorded by this diagnostic subsystem, and it sends no additional network packets or changes to teleport timing.

Auto Clear and Clear to Blood also start diagnostics automatically. Nested routes and controllers joining within the ten-second post-run window retain the incident history rather than resetting it. Post-run capture ends ten seconds after the last active controller stops. `[Crits Packet Sources]` reports split packet types by their observed send call site: `auto-clear/beam`, `auto-clear/cast`, `etherwarp/prepare`, `etherwarp/use`, `etherwarp/enforce`, `etherwarp/release`, `blood-run/clickDoor`, other addon/upstream methods, `client-other`, or `protocol`. Method names can include compiler-generated suffixes. `client-other` identifies a vanilla/unknown call site, not proof of manual input or a particular other mod. `unattributed-write` means no retained send-site tag was available. Only action/movement packet attempts capture stack frames; normal protocol traffic uses a fixed label. Tags use packet identity across the client/network thread boundary, expire after 30 seconds and are capped at 4,096 entries.

The source tables distinguish send attempts from packets queued to the channel; a channel write is not server acceptance. Source counts begin when diagnostics start, so their initial baseline can be empty. Receipt of the server's packet-rate warning or lobby-kick message immediately writes a `SERVER_RATE_LIMIT` snapshot, including active controller owners. Reproduce once with the same settings, keep Minecraft open at least ten seconds afterward, then inspect this instance's `logs/latest.log`; `/crit etherwarp packets` remains available for an additional manual report. No attack, rotation, teleport timing or rate setting is changed by this instrumentation. Fourteen regression checks cover attribution, identity isolation, cross-thread lookup, expiry/bounds and retained history across nested runs.

**Speculative chaining is now implemented.** With the new `Speculative Chaining` setting enabled (default), `/crit etherwarp run` preflights the remaining route from a chain of predicted sources, using the modeled landing plus the upstream/observed 0.05 offset. It retains initial 150 ms sneak preparation, then submits up to **four outstanding uses in the same client tick**, without a confirmation wait between those uses. Acknowledgements reopen the bounded window for further batches. Routes over 64 remaining hops are refused in this mode. This is zero-client-tick batching within a prediction window, not instantaneous server-confirmed travel or unlimited packet throughput.

`/crit etherwarp run confirmed` selects the previous acknowledgement-gated runner. `Speculative Chaining` can also be disabled in settings. `Predict Run Camera` (default on) displays the last pending landing immediately through a first-person camera-position hook. It does not move the local physics entity or rotate the view. Predicted progress and confirmed progress are displayed separately; completion is reported only after all queued landings are confirmed.

The speculative queue validates acknowledgements in order, ignores duplicate teleport IDs, and drops its visual/pending predictions on mismatch, timeout, stop, disable, disconnect, or world reset. Normal server teleport processing is not cancelled and no teleport IDs or confirmations are fabricated. Consequently a mismatch returns the view to the authoritative player position. Stopping cannot recall uses already sent; later server corrections still apply normally. Queue state tests cover bounded same-time dispatch, ordered and duplicate acknowledgements, mismatch cleanup, timeout and explicit stop.

This implementation follows the pending-source/camera-reconciliation pattern reviewed in [NoammAddons 1.3.4 NoRotate](https://github.com/Noamm9/NoammAddons/blob/1.3.4/src/main/kotlin/com/github/noamm9/features/impl/misc/NoRotate.kt), but owns its queue because upstream's predictor is private and derives Etherwarp classification from local sneak input. **Disable NoRotate and wait for its pending predictions to clear before speculative execution.** The feature refuses competing prediction instead of silently changing upstream settings. It reuses the existing Etherwarp rules, game-mode prediction-sequence invoker and packet sender. Hypixel acceptance, packet limits, live reconciliation and visual transitions remain unverified; a previous server packet-rate kick is not resolved merely by prediction.

Current low-latency execution removes the artificial 400 ms post-acknowledgement interval. Only the first hop has the 150 ms sneak preparation; subsequent hops retain the server-facing sneak hold and prepare/use on the next available client tick after confirmation, without another artificial preparation delay. The sender no longer repeats sneak/look immediately before use, restores them only when the run ends/stops, and avoids replacing rotation packets that already carry the intended angles. One item use remains outstanding at a time. This is not true zero-tick multi-hop travel: server acknowledgement and client tick scheduling still apply. Hypixel packet-limit acceptance and live timings require testing; no anti-kick guarantee is made. This supersedes the old per-hop timing descriptions below.

- `/crit etherwarp run` executes the remaining steps of an already calculated route. No automation starts merely from enabling the feature or calculating a route.
- `/crit etherwarp stop` cancels execution while retaining the route. `clear`, recalculation, target changes, disable and world invalidation also stop it.
- The runner leaves the mouse/camera and local key state untouched during sends. It first sends modern player-input sneaking when needed and a rotation packet, waits at least 150 ms across client ticks, then synchronizes the held slot, allocates the vanilla prediction sequence and sends the main-hand use-item packet with the validated yaw/pitch. It holds the server-facing sneak/look state until acknowledgement or cancellation/timeout; ordinary outgoing rotation and input updates are rewritten during that hold while preserving movement coordinates and other input flags. On release it restores current local controls; on a matching acknowledgement it preserves the pre-acknowledgement camera view. The previous immediate same-tick restoration was replaced because deferred ability processing may observe restored state. This is a timing hypothesis, not a verified diagnosis of the observed timeout.
- Minecraft 26.2 uses `ServerboundPlayerInputPacket` for the sneak flag; the old sneak player-command enum entries do not exist. The sender uses a registered game-mode invoker mixin for carried-slot synchronization and prediction sequence allocation rather than guessing sequence IDs.
- Exactly one use may be outstanding. A server player-position packet must confirm the predicted landing within the same route tolerances; a client-side zero-ping position change alone does not advance execution. There is a 400 ms interval after each confirmed landing and a 3000 ms acknowledgement timeout. Timeout or mismatch stops without retrying.
- Local logs record each use's target, source eye, yaw/pitch, sneak flag, prediction sequence and predicted landing, received server teleport positions, and actual position on failure. These diagnostics distinguish sends and observed corrections; they do not prove that Hypixel accepted the ability.
- During explicit packet execution, standing/crouching eye-height changes do not trigger the passive planner's pose invalidation. Each outgoing aim still uses the packet-sneak eye height and is revalidated. Other poses (swimming, flying, sleeping, etc.) stop execution. AOTE/AOTV passive guidance also keeps the fixed crouch-eye model: local standing/crouching changes do not invalidate it. A conduit route modeled from the current pose still invalidates on an actual eye-height change.
- The same item/slot must remain selected. Movement input, a screen opening, invalid player state, unavailable geometry, failed aim/range validation or upstream teleport precondition rejection stops execution. The runner checks the packet-sneaking eye height against the next ray; if this differs enough from the planned pose to obstruct the target, recalculate while crouching.
- NoammAddons NoRotate's zero-ping prediction classifies AOTE/AOTV from the **local** sneak key. If NoRotate is enabled while the local sneak key is not held, packet-only AOTE/AOTV execution is refused to prevent incorrect instant-transmission prediction. Disable NoRotate for packet-only sneak or keep the local sneak key held. The runner never silently changes NoRotate configuration.
- Routes and server equivalence remain **UNVERIFIED**. Packet signatures and vanilla sneak/sequence behavior were inspected against Minecraft 26.2 bytecode. Successful execution on Hypixel, server/protocol translation, camera preservation, latency and NoRotate coexistence require live testing; automated controller tests do not establish those outcomes.

## Settings

| Setting | Default | Behavior |
| --- | --- | --- |
| Feature toggle | Off | Registers/unregisters listeners and cancels work on disable |
| Maximum Etherwarp Range | 61 | Also limited by held item; no edge exceeds the selected ray range |
| Include Half-height Targets | On | Allows supported fractional collision tops |
| Shape Targeting (Experimental) | Off | Uses outline-shape ray intersection instead of upstream whole-cell targets |
| Surface Landing (Experimental) | Off | Uses actual collision top, including bottom slabs; default uses rounded-up upstream clearance height |
| Show World Route | On | Block outlines, numbers and connecting lines |
| Show Aiming Marker | On | Next precise aim marker; independent of full route visibility |
| Show Yaw and Pitch | On | HUD angle output |
| Show Route HUD | On | Draggable upstream HUD |
| Enable Debug Visualization | Off | Adds block-coordinate labels and prints the completed route |
| Route Color | Blue/purple | Future-step color |
| Angle Precision | 3 | 0–6 decimal places; underlying aiming data retains float rotations |
| Automatic Route Progression | On | Advance on expected arrival; warn and clear on an unexpected jump |
| Search Budget | 3000 ms | Background search deadline, 100–30000 ms |
| Maximum Search Nodes | 10000 | 100–100000 visited landings |
| Snapshot Horizontal Radius | 64 | 16–128 blocks around the source, square bounds |
| Snapshot Vertical Radius | 48 | 16–96 blocks, clipped to world height |
| Aim Samples Per Edge | 768 | 200–4096 witness-ray tests |

All normal settings and HUD transforms use NoammAddons persistence. Altering search/mechanics settings invalidates active work. Display settings apply immediately.

### Time-budget troubleshooting and fast pass

If calculation reports a time budget, it has not established that no route exists. Increase **Search Budget** to 15000 ms in the feature settings and recalculate while stationary. Failure messages include expanded-node and ray counts.

The controller first tries a cheaper 24-ray-per-edge BFS for up to one quarter of the total budget (at most one second). All face centers are tested before refining a face. Candidates within a FIFO BFS layer are ordered toward the goal without changing edge costs or dropping candidates. If the quick graph finds no route, the detailed visibility search receives the remaining budget. A quick-pass route can have more hops than an undiscovered detailed-visibility route; it remains **UNVERIFIED**, never a certified global minimum. The detailed narrow-opening fallback remains enabled in the second pass.

## Architecture and threading

- `Geometry` contains immutable coordinates, AABBs and Minecraft rotation conversion. Yaw is `degrees(atan2(-dx,dz))`; pitch is `-degrees(atan2(dy,hypot(dx,dz)))`, clamped to [-90,90]. Rotations are float-rounded before validation.
- `EtherwarpSnapshotCapture` copies only loaded real client chunks on the **client thread**, with a 3 ms / 24000-cell tick budget. It does not force-load chunks and excludes Bobby fake chunks. Context-sensitive collision/outline shapes are evaluated at their real positions.
- `EtherwarpWorldSnapshot` uses unsigned-short palette indices (two bytes per cell), immutable shape lists, and an explicit unknown palette entry. No Minecraft world, entity, shape, or chunk object is accessed by the solver thread.
- `EtherwarpLandingValidator` requires center support, configured partial-height support, the helper's two-cell clearance rules, and collision-free player dimensions. Eye height and player body dimensions are captured independently from the player's actual pose.
- `EtherwarpTargeting` traces a unit ray using voxel DDA. Upstream cell mode treats the first non-passable cell as the hit; experimental shape mode intersects its outline AABBs. Every successful aim is re-traced using the **float-rounded yaw/pitch**, not just a double-precision point-to-point test. Rays entering unknown geometry fail conservatively.
- `EtherwarpVisibility` projects obstruction vertices onto target faces to derive additional interior candidate points near occlusion boundaries. Fast face centers/interiors, edge-adjacent and near-corner points are tried first; projected candidates and breadth-first face subdivision follow. Every candidate still passes the same targeting validator.
- `EtherwarpPathSearch` generates edges lazily, checks a direct goal edge before indexing intermediates, discovers/caches landing positions in chunk buckets, range-prunes candidates, and uses a FIFO queue with parents. Its bounded LRU caches 2048 edge results. Landing indexing is limited to four times the node budget, capped at 200000 entries; reaching this cap reports an incomplete memory-budget result. It returns the first goal in BFS layer order, minimizing hops in the graph it successfully discovers.
- `EtherwarpPathFinder` owns cancellation tokens, settings, current generation, route state, snapshot capture and one daemon worker. Search progress is marshalled to the client thread at most ten times per second. Results from cancelled generations are discarded.
- `EtherwarpRouteRenderer`, `EtherwarpPathHUD` and the `CritCommands` provider with its `EtherwarpCommands` branch reuse upstream rendering, HUD, settings and command registration. The feature and command provider remain Kotlin objects under the scanner's `com.github.noamm9` tree.

Snapshots are capped at **8 million cells** (16 MB of cell indices, plus palette and bounded graph data; freezing temporarily duplicates the cell array). The default region is approximately 1.6 million cells before world-height clipping. A 50-million-cell global snapshot/search is not implemented or benchmarked. Large trips require moving closer or changing bounded radii, and no bounded result is represented as globally complete. This avoids an all-pairs graph or a full-world scan every tick. Landing indexing is lazy, but the selected bounded snapshot itself is captured in full before searching.

## Mechanics evidence and uncertainty

The primary implementation reference is [NoammAddons 1.3.7 EtherwarpHelper](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/utils/items/EtherwarpHelper.kt), inspected alongside the user's exact release JAR.

Confirmed from that client implementation: item range is 57 plus transmission tuners; target traversal uses whole voxels rather than vanilla outline raycasting; certain collision-bearing blocks are ignored; signs/banners/tripwire hooks/pressure plates are special non-passable targets; skulls, repeaters, comparators, pots and ladders block destination clearance; collision top is rounded up for clearance, followed by two headroom cells. Those special passability/clearance classifications are mirrored at capture time. A solid ceiling block can be targeted from below and landed above if its upper headroom is clear; no collision-free swept movement through that ceiling is required.

**Not confirmed against Hypixel's server:** precise range endpoint acceptance, shape vs whole-cell selection, actual slab landing height, unusual partial-block support, client/server legacy block substitutions, exact crouching eye offset, and any additional exceptions. AOTE/AOTV rays use the modeled crouching eye throughout planning, guidance, drawing and execution; conduit planning uses the current pose. With ZeroPingCamera off, the addon subtracts the measured local eye height from the modeled eye. The 1.3.7 helper adds that height back with forceSneak disabled. The experimental settings isolate two particularly uncertain rules. The default rounded slab landing may predict feet above the visible slab surface; enable surface mode only after verifying your target case. The body-clearance test may conservatively reject targets upstream would allow.

Projected boundary sampling and subdivision can find thin visible portions, including a tested 0.0002-block-wide synthetic slit, but do **not** prove visibility completeness. Obstruction gathering and candidate counts are bounded. General polyhedral angular arrangements, exact occlusion-region subtraction, measure-zero boundary cases and complete server-equivalent targeting remain future work. Finite floating-point witnesses also cannot guarantee server execution under latency or differing state. No failed ray sample is treated as a mathematical proof that an edge does not exist.

## Invalidation and progression

Block changes in the captured volume cancel work and clear snapshots, caches, angles and render data. Loaded-chunk identities are checked every ten ticks, including formerly unloaded chunks; changes cause invalidation. World changes clear the target as well. Disconnect, disable, target changes, relevant settings changes, eye-height/pose changes, or source movement during computation prevent stale use. Upstream block events are marshalled onto the client thread, so a change is processed at the next scheduled client task; chunk replacement detection can lag up to ten ticks.

The next ray is revalidated from the current eye every tick against the captured data. Obstructed/unknown rays suppress the aim marker and warn to recalculate. A valid arrival is within 0.4 blocks horizontally and 0.25 vertically of the predicted landing. An unexpected movement exceeding two blocks marks deviation. Short arrivals also advance; walking to a waypoint can count as arrival because client position changes cannot authenticate that Etherwarp caused the movement. Disabling automatic progression keeps the selected step fixed. Significant ordinary walking drift should be resolved by recalculating.

## Build and tests

Select JDK 25 (`JAVA_HOME` and Gradle JVM). The wrapper now exists:

```powershell
.\gradlew.bat build
.\gradlew.bat etherwarpCoreTest
.\gradlew.bat runClient
```

`build`, `check`, and `test` invoke a dependency-free Java executable test harness. The standard test discovery engine is intentionally unused; assertions throw to fail the `etherwarpCoreTest` Gradle task. No extra runtime or test libraries are required.

The suite covers direct edges, beyond/exact range boundaries, blocking obstacles, actual two/three-hop geometry, directed BFS, diagonal/vertical targets, ceiling underside targeting, bottom slab modes, headroom, obscured centers, narrow openings, corner rays, yaw/pitch directions, a longer-distance/fewer-hop choice, zero steps, unreachable certified graphs versus unresolved sampled graphs, unknown cells, cancellation/deadlines, snapshot immutability, modified geometry, targeting-mode differences, passability exceptions, world bounds, route progression and deviation. It also compares 200 seeded directed graphs to an independent complete-adjacency-matrix BFS and includes a small fully constructed geometric adjacency fixture. These prove the tested algorithm properties; they do not prove Hypixel physics.

Development smoke launch reached Minecraft 26.2 graphics/resource initialization with NoammAddons class discovery and the addon initializer completing. The original enhanced-redefinition JVM option failed on standard JDK 25; it is now opt-in with `-PenhancedClassRedefinition=true` for a supporting JVM. The unauthenticated dev session produced upstream account/API/network failures. Windows screenshot capture timed out twice, so GUI appearance, in-world command execution, live rendering and route progression have **not** been visually verified. No real Hypixel connection or teleport was tested.

## Manual Hypixel acceptance procedure

1. Back up your instance/config. Install the runtime addon and exact dependency. Confirm the feature appears in `UNTITLED`, its controls render, `/crit` does not conflict, and disable/re-enable removes/restores its HUD.
2. In a safe known area, hold the intended item and crouch if required. Measure one direct full-block target. Compare `/crit etherwarp route` angles/aim to the upstream overlay, perform it manually, and record actual feet position.
3. Repeat in all cardinal directions, diagonally, straight up/down, at elevations, and at the 61-block boundary with a fully tuned item. Repeat with a 57-block item to verify the item cap.
4. Repeat with bottom/top/double slabs, stairs, fences, thin obstacles, glass, water, signs, ladders, skulls, redstone components, and empty/dense headroom. Record both rule modes and predicted versus actual landings; never infer a server rule from a successful client ray alone.
5. Test one-block ceiling underside targeting with clear space above, then a blocked-headroom control. Do not merge a server-specific exception until it has a reproducible fixture and a regression test.
6. Build a partially hidden block and a narrow opening whose center is blocked. Confirm the selected marker hits the intended block and the manual teleport succeeds. If a visible route is missed, keep the result unverified and record the geometry.
7. In normal guidance, follow a multi-step route, test a short hop, deliberately land elsewhere, switch pose, and use recalculate/clear mid-search. Confirm there is no automatic rotation, clicking or teleportation until `run` is explicitly issued. Separately test packet execution on a short known route: verify unchanged camera, one outstanding use, server-confirmed progression, stop/clear cancellation, wrong-landing cancellation, timeout without retry, held-item changes and NoRotate compatibility. Do not treat the automated state-machine suite as a live packet test.
8. Break/place an intervening block, replace/unload/reload a chunk, change dimensions and disconnect during capture/search and after route completion. Confirm warning/cancellation, cleared markers, and no stale result reappearing.
9. Restart to check setting/HUD persistence. Test default and maximum budgets while monitoring frame time and memory; 50-million-cell performance has not been certified.

## Changed-file manifest

New feature files:

- `src/main/java/com/github/noamm9/untitled/etherwarp/core/Geometry.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpWorldSnapshot.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpRules.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpLandingValidator.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpTargeting.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpVisibility.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpPathSearch.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpRayGraph.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpTerrainCache.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpRouteGuard.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpPredictionQueue.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/PacketTrafficMeter.java`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpPacketDiagnostics.kt`
- `src/main/java/com/github/noamm9/untitled/mixins/PacketDiagnosticsMixin.java`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpSpeculativeRunner.kt`
- `src/main/java/com/github/noamm9/untitled/mixins/SpeculativeCameraMixin.java`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpDungeonTerrain.kt`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpRouteProgression.java`
- `src/main/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpRunController.java`
- `src/main/java/com/github/noamm9/untitled/mixins/PacketGameModeAccessor.java`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpPacketSender.kt`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpSnapshotCapture.kt`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpRouteRenderer.kt`
- `src/main/kotlin/com/github/noamm9/untitled/etherwarp/EtherwarpPathHUD.kt`
- `src/main/kotlin/com/github/noamm9/untitled/features/impl/untitled/EtherwarpPathFinder.kt`
- `src/main/kotlin/com/github/noamm9/untitled/commands/EtherwarpCommands.kt`
- `src/test/java/com/github/noamm9/untitled/etherwarp/core/EtherwarpCoreTest.java`

Build/documentation changes:

- `build.gradle.kts`: executable test harness, standard-JDK-compatible dev launch, correct license inclusion, explicit Maven Central.
- `src/main/resources/untitled.mixins.json`: registers the game-mode invoker used by explicit packet execution.
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`: official generated Gradle 9.5.1 wrapper files.
- `gradle/wrapper/gradle-wrapper.properties`: distribution SHA-256 verification.
- `README.md`: quick usage and feature guide link.
- `AGENTS.md`: updated setup status and feature documentation reference; originally created in the preceding documentation task.
- `docs/ETHERWARP_PATHFINDER.md`: this guide, mechanics uncertainty, manual verification and file manifest.

No commits or pushes were made. Upstream dependencies, template identity, and unrelated example features were preserved. Local build products, downloaded tooling, dev-game files and logs are not source changes.

## Fast room-corridor search

The dungeon planner uses a bounded, goal-directed room/doorway graph with corridor-only refinement. It no longer falls back automatically to the broad outward-ray graph. See [the performance guide](FAST_DUNGEON_PATHFINDING.md) for timing, geometry checks, pose handling, and the 500 ms target.

## Slime landing exclusion and Blood-arrival incident (November 8, 2026)

Slime blocks are excluded by the shared Etherwarp landing validator, Auto Clear landing selection, Wither Impact safety checks, and Blood Camp standing-point recording/validation. Slime metadata participates in room connectivity fingerprints; existing stored scores cannot bypass the changed terrain rules. Regression coverage rejects slime in both rounded and surface models while preserving neighboring stone.

For the 04:39:10 local instance log incident, Clear to Blood completed and Camp refused to start because Noamm Blood Mobs Triggerbot was enabled. A server rate-limit message arrived at 04:39:11 after Crits owners had stopped. At reporting time the local one-second write count was 51 and the 100-ms count was 4; these are local observations, not proof of Hypixel's limit or the cause of the kick. The previous timeline emitted only two seconds. Incident dumps now include up to ten seconds of retained bounded queue/write metadata (maximum 1024 entries), without adding any ten-second limiter or changing action cadence. Disable Noamm's Blood Mobs Triggerbot before attempting the separate automatic Crits Blood Camp sequence; the competing feature is never silently modified.

Verified: full JDK 25 wrapper build, existing suites, 94 Etherwarp checks and 31 shared-budget/diagnostic checks. Live slime avoidance and the cause of this server kick remain subject to in-game verification.

## Bounded two-leg timeout recovery (November 8, 2026)

At the user's explicit request, confirmed automatic Etherwarp can recover from a landing-confirmation timeout by changing the source angle. This supersedes the older blanket no-retry description for this specific bounded case. Recovery is allowed only when the actual player position remains within 0.35 blocks of the recorded send position, with unchanged item/ownership/world controls. Unexpected movement or mismatched server positions still stop the run. A late server teleport during recovery preparation invalidates the unchanged-position check.

Before sending anything, a worker validates both legs: actual source → unique alternate support → original failed target. Both legs currently require direct valid targeting witnesses, a stronger condition than mere graph connectivity. A reachable alternate with no onward witness is rejected. The remaining original route is preserved after the failed target. Terrain is checked again before accepting the detour, and normal live geometry/aim checks run at every send after server-confirmed arrivals. Candidate scans are bounded to 250 ms and loaded safe geometry; ten unique alternate selections are permitted per obstruction. Near-room candidates stay within the captured source room when mapped. No carpet/slime or unknown clearance is accepted.

If an alternate times out while position remains unchanged, the next unused alternate is checked. A pre-use rejection during recovery similarly moves to another candidate without sending a use for the rejected one. Both legs execute through the existing one-outstanding-use server-confirmed runner and shared short-window budget. There is no speculative burst or local teleport assumption. No viable two-leg candidate, ten attempts, user input, death/health limits, disconnect, altered item/settings/world or unexpected movement stop recovery. Single-hop emergency miniboss escapes and explicitly single-hop Blood Camp moves opt out of added detours.

Auto Clear now has ten candidate-goal attempts rather than four and considers safe closer floor supports, including beneath ordinary mobs. If a visible attack landing cannot be found for an ordinary mob, it can plan toward a safe nearby support without requiring immediate attack visibility; it re-evaluates after arrival. Already-at-goal positions that still do not permit combat are marked tried to avoid a zero-hop loop. A completely invalid original destination is never accepted merely to spend ten attempts.

Verification: full JDK 25 wrapper build, existing suites and 97 Etherwarp executable checks passed. Added tests validate both detour witnesses, the original return target, distinct alternates, rejection of one-leg-only routes, cancellation, unchanged/invalid position and the ten-attempt boundary. Actual timeout reconciliation and server acceptance require in-game testing; prevalidated geometry does not prove Hypixel will accept a use.

### Mort landing exclusion

Mort is identified from the loaded NPC name or floating Mort label. His occupied block column, support landing and head-height landing are excluded from planning using immutable dynamic boxes attached to the terrain snapshot. This does not alter block/ray geometry or persist NPC occupancy in the terrain cache. Confirmed and speculative runners recheck loaded Mort occupancy before use; Wither Impact safe-landing checks share the exclusion. Workers receive only captured boxes. Regression checks verify occupied supports/head landings are rejected, adjacent supports remain available, and clearing dynamic exclusions does not mutate terrain. Build and executable checks passed; actual NPC-name recognition and routing around Mort require live verification.
