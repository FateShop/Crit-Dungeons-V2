# Dungeon Auto Clear

This is a separate feature in the addon's existing `UNTITLED` category, disabled by default. Saved enablement does **not** start a session. It requires an explicit Start action inside a mapped dungeon room, as the Mage class, outside the floor boss area.

Open `/crit`, choose **Auto Clear**, and press **Start room clear**. Alternatively use:

```text
/crit clear start
/crit clear stop
/crit clear status
```

Put a **Wither Blade with Wither Impact** (Hyperion, Astraea, Scylla, or Valkyrie) and **Dark Claymore** in the hotbar. An **Etherwarp-capable item** is optional for fallback movement when Wither Impact cannot find a safe approach. The controller finds them by SkyBlock item ID / upstream ability information and selects the needed slot automatically. It restores the original slot when stopping if the selected slot is still the one it owns.

## Behavior

1. Lock the current Noamm mapped `UniqueRoom`. Only eligible loaded entities in that same room are considered. It does not clear adjacent rooms or automatically start in the next room.
2. Resolve starred armor-stand health tags to actual living entities, using the pinned upstream StarMobESP rules: star `✯`, health suffix `❤`, ID offset one (three for Withermancers), then a nearby living-entity fallback. Dead health tags, armor stands, teammates, the local player, and floor Withers are excluded. Known miniboss NPC names follow the upstream classifier.
3. Acquire the nearest eligible target using full three-dimensional distance. Keep that target until it disappears, dies, or the session stops. A miniboss that breaches the lower standoff distance takes priority over an ordinary mob while no teleport is in flight.
4. Prefer Wither Impact movement using the automatically selected scrolled Wither Blade. Reuse pinned NoammAddons 1.3.7 `TeleportUtils` capability/interaction guards and `InstantTransmissionHelper.predictTeleport(10.0, ...)`, the same predictor used by upstream's Wither Impact path. Try a bounded set of forward/angled directions. Require at least one block of progress, a loaded supported landing, collision clearance, a clear block line of sight, no fluid/hazard and an in-room sampled corridor. Avoid dangerous proximity to minibosses. If no useful Impact direction exists, resolve an in-room Etherwarp landing and use the bounded room planner as a fallback. Without an Etherwarp item, stop with a specific fallback explanation rather than using an invalid slot. Cast Wither Impact against ordinary mobs when close enough and visible; low attack casts reduce overshoot, and predicted movement is confirmed before another action.
5. For minibosses, use Dark Claymore **ranged left-click mage beams**, not vanilla melee attacks. Default preferred standoff is ten blocks with a two-block tolerance. Retreat starts half a block below the preferred band (7.5 blocks with the defaults), while visible positions from that threshold up to fifteen blocks keep firing mage beams. This deadband avoids repeated retreats at 7.8–8.0 blocks. Retreat landings must reach at least the preferred standoff and gain at least two blocks of separation; tiny movements just across the old boundary are rejected. Wither Impact retreats aim toward the outer half of the band (eleven blocks by default); Etherwarp retreat scoring also favors that separation over a nearby marginal landing. Landing candidates still aim for the preferred distance and avoid other known minibosses' close range. Brief occlusion waits 300 ms before repositioning; after a confirmed move, another non-emergency reposition waits 750 ms. Close-range retreat bypasses those positioning waits, but still obeys the shared traffic budget. The fifteen-block beam cap is a local model, not a server-verified range guarantee.
6. Recalculate an unstarted approach when the target moves over two blocks **and** the selected landing no longer gives a useful attack position; these movement restarts are at least 500 ms apart. A target entering attack range can cancel an unstarted search immediately. Let an active teleport chain finish its existing confirmation before changing weapons or targeting another mob. Recheck distance and visibility after arrival. Up to four failed landing candidates may be tried. Moving targets and failed approaches are time bounded.

No mob positions or block data are invented for unloaded terrain. If no feasible landing is available, the session stops. If no loaded eligible targets are seen for 1.5 seconds, it begins bounded coverage of loaded room viewpoints. Empty scans never count as completion. A calibrated server dungeon-map white (`CLEARED`) or green (`GREEN`) check mark confirms completion; collecting every secret is not required.

## Controls and cleanup

Survival follow-up: nearby ordinary hostile entities and non-starred hostile health tags within seven blocks are now considered defensive targets. Ordinary mobs within five blocks take priority over pursuing a miniboss. Nearby crowd pressure, a close miniboss, health below 70% under pressure or a recent health drop can trigger a downward, safe-landing Wither Impact to clear pressure/use the blade's defense. Defensive uses retain the shared packet budget and configured attack interval, with an additional 750 ms repeat guard. A pending teleport is never interrupted with a weapon change or second ability; confirmed multi-hop travel can pause at its next acknowledged landing for defense. Miniboss landing candidates avoid ordinary mobs within 5.5 blocks. A room checkmark no longer ends combat while ordinary hostile mobs remain within five blocks. These changes do not guarantee survival in Master Mode; low-health/death and uncertain teleport acknowledgements still stop the run.

Miniboss transport follow-up: miniboss fights use Dark Claymore beams and Etherwarp for required positioning; they no longer switch to Wither Impact for movement. Ordinary starred-mob movement and room coverage retain Wither Impact. This reduces the ability/weapon churn seen in the Layers Lost Adventurer run; it does not prove the cause of a server kick. If an unsent Etherwarp hop cannot be revalidated after the previous confirmed landing, Auto Clear rejects that approach and chooses another from its actual position within the existing four-candidate bound. Map travel, doorway approach and room coverage similarly use their existing bounded retries. Pending uses, divergent landings, acknowledgement timeouts, manual input and other failures remain hard stops. No packet-limit values were changed.

Etherwarp (confirmed and speculative), Wither Impact attacks/movement/room coverage, mage beams and Blood door clicks share one local traffic budget. It observes actual outgoing channel writes from all client sources and checks headroom before an automated action starts. Current conservative targets are 60 writes in one second and 8 in 100 ms (the ten-second cap has been removed); estimated action costs remain reserved for 250 ms while writes/teleport responses arrive. These are local tuning values, not known Hypixel thresholds or an anti-kick guarantee. Normal client packets and required acknowledgements are never cancelled/delayed by this budget. Cleanup/restoration also remains immediate. A denied action stays unsent and does not start its landing-confirmation timeout or queue a catch-up action. `[Crits Packet Budget]` logs explain waiting; packet-source diagnostics remain enabled for comparison.

Impact movement is resolved before changing weapons, so a failed prediction no longer switches to the Wither Blade and immediately back to Etherwarp. Mage beams omit aim/restore rotation packets when the local camera already has exactly the required aim. When different aim is needed, both packets remain to preserve the camera/server rotation behavior.

Settings in the existing ImGui configuration drawer use normal Noamm persistence:

| Group | Setting | Default |
| --- | --- | --- |
| Combat | Wither Blade Approach Distance | 5 blocks |
| Combat | Wither Impact Interval | 250 ms |
| Combat | Mage Beam Interval | 250 ms |
| Positioning | Wither Impact Movement | Enabled |
| Positioning | Miniboss Standoff | 10 blocks |
| Positioning | Standoff Tolerance | 2 blocks |
| Controls | Stop Below Health | 35% of client health |
| Controls | Room Search Timeout | 90 seconds per consecutive search |
| Controls | Target Timeout | 45 seconds |
| Controls | Stop On Manual Input | Enabled |

Sessions stop on room/world changes, entering the floor boss area, death, low client health, a missing required item, disabling either required module, opening a screen, explicit Stop, or a navigation failure. Manual movement/attack/use/jump/slot input also stops when its setting is enabled. Opening chat therefore stops an active session before a status command can be entered. There is no separate combat HUD in this initial version.

The Etherwarp feature is temporarily enabled if needed and restored to its original enabled state on Stop. Its previously selected route is replaced by the session. The existing teleport packet timing and runner are reused. Wither Impact uses the native prediction sequence and carried-slot synchronization. Mage beams send a server-facing aim rotation, one arm swing, and restore the original server-facing rotation; the local camera is not rotated. Combat actions are spaced independently from teleport timing, and each weapon selection settles for at least one client tick before attacking.

## Code and verification

- `DungeonAutoClear.kt`: session, target lifecycle, weapon selection, navigation orchestration, cleanup.
- `DungeonClearWorld.kt`: pinned-source detection recipe, room filtering, bounded landing search.
- `DungeonClearCombat.kt`: sequenced right click and mage-beam swing.
- `DungeonClearPolicy.java`: Minecraft-independent target/range/timing decisions.
- `DungeonClearPolicyTest.java`: room/death filtering, distance boundaries, blocked aim, tag parsing, cooldown, and active-teleport interruption regressions.
- `CritMenuScreen.kt` / `DungeonCommands.kt`: GUI and explicit session commands.

Build/check with JDK 25: `./gradlew.bat build`. Tests do not emulate Hypixel. Validate mob-name associations, actual Wither Blade scrolls/landing behavior, mage-beam hits, class detection, moving-target retreats, weapon swaps, health-stop behavior, room boundaries, and manual Stop in a live dungeon. This implementation cannot guarantee survival or server acceptance.

Upstream recipes inspected at the pinned release:

- [StarMobESP detection](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/features/impl/dungeon/StarMobESP.kt)
- [ScanUtils room lookup](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/utils/dungeons/map/utils/ScanUtils.kt)
- [DungeonListener class/team state](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/utils/dungeons/DungeonListener.kt)

No upstream mod is modified or bundled again.

### Diagnostics for approach failures

Automatic goal selection no longer prints the manual `Use /crit etherwarp calculate` prompt; the controller already calculates automatically. `latest.log` records acquired entity ID/name/type, miniboss classification, selected goal, rejected-search reason, and movement-triggered replanning. This makes miniboss detection distinguishable from route/execution failures. A speculative preflight rejection occurs before that chain sends any uses. Execution now rechecks saved planner rays and uses the configured visibility budget rather than the former hardcoded 24 samples. Genuine obstruction and missing server confirmations still stop the session.

## Wither Impact movement and confirmation

All four scrolled Wither Blades (Hyperion, Astraea, Scylla, Valkyrie) share this movement path. The selected item must report `TeleportUtils.WitherImpact`; its name alone is insufficient. Etherwarp is now optional for standalone Auto Clear, used when no safe Impact approach is found. Dark Claymore is still required for the configured mage-beam miniboss behavior. Cross-room map travel still needs its Etherwarp item.

The ability has a modeled maximum range of ten blocks, not a guaranteed ten-block displacement through every obstacle. Prediction can end earlier at obstructions. Normal approaches must reduce target distance without landing directly inside the target. Miniboss movement must improve distance toward the preferred standoff and never land below its lower bound; Dark Claymore remains the actual miniboss attack. A retreat can also use Impact when its predicted endpoint satisfies those rules.

Movement casts use the existing `Wither Impact Interval` (default 250 ms), settle the selected slot for at least 50 ms, and send one sequenced item-use packet without moving the local camera or mouse. Only one moving cast is outstanding. Auto Clear waits for an actual received server-position packet before selecting another weapon, changing targets, casting or starting Etherwarp. A confirmation more than 1.5 blocks from prediction stops the session. Missing confirmation after 1.5 seconds stops without resending. Local NoRotate prediction alone cannot confirm a hop; duplicate packet IDs cannot confirm the next hop. Existing world/room/manual-input/health stops clear pending state.

Movement uses the upstream mana/location/NPC targeting guard. Landing and sampled-path chunks must be actually loaded, excluding Bobby fake chunks. These are conservative client checks, not a server-authoritative Wither Impact simulation or a guarantee of mana cost, damage, survival or exact displacement. Incoming/outgoing movement logs identify predicted and confirmed landings for live diagnosis. Movement casts count as Wither Impact uses in the action counter.

Verification includes 20 dependency-free checks for approach/overshoot, miniboss standoff and retreat, non-finite ranges, one outstanding cast, real confirmation, normal height offsets, duplicate acknowledgements, timeout, divergent landings and cleanup. The full build also runs the existing clear, room-search, map, travel, connectivity, overlay and Etherwarp checks. Compilation verifies signatures against the pinned JAR; live dungeon prediction/ability acceptance still needs testing.

## Follow-up: early stop on fallback item refresh

The inspected Layers run confirmed five Wither Impact movement casts, found a four-hop Etherwarp fallback in 211 ms, then stopped before its first use with `Held item changed`. Another miniboss attempt hit the same guard. It did not report the room as cleared. The old guard combined selected-slot changes and `ItemStack.isSameItemSameComponents`, so its log could not distinguish a real switch from a server component refresh.

The runner now checks stable identity (Minecraft item, SkyBlock item ID, UUID when supplied), selected slot, Etherwarp capability and range. Cosmetic/component refreshes with unchanged identity and capability no longer cancel a run. A real slot switch, item replacement, loss of Etherwarp, or range change still stops. For UUID-less items, identity is necessarily limited to base item/ID and capability in the same slot. Logs report the precise rejection plus expected/actual slot and identity, or report a component refresh that was allowed. Ten regression cases cover these distinctions. No current log identifies which component changed in the original failure; the new instrumentation makes future cases distinguishable.

## Server-confirmed completion and room coverage

Completion uses the pinned `HotbarMapScanner.getTile(...)` state for the locked room's non-separator tiles, gated by `MapUtils.calibrated`. Noamm fills those states from `ClientboundMapItemDataPacket` via its `MapUpdater`/`HotbarMapScanner`, decoding white and green check marks. One checked section of a connected multi-section room is sufficient. Neither a locally empty entity scan, discovery state, elapsed idle time, secrets count nor an exhausted viewpoint list can certify a clear. Puzzle rooms are skipped.

After 1.5 seconds without a detected starred mob and without a map check mark, Auto Clear searches supported, collision-checked viewpoints across the loaded room footprint. It enumerates every column in the union of full room sections, including section edges and internal joining strips/junctions, and all supported loaded floor heights. A global 512-candidate cap has been removed. Actual viewpoints use six horizontal / three vertical blocks of coverage spacing. Untouched sections/floors take priority over revisiting the starting section; failed approach attempts also rotate priority without pretending the point was visited. Distance breaks ties. 1x2, 2x2, 5x1, vertical strips and irregular connected footprints use the same section-based logic; missing corners are not filled as a rectangle. New terrain requests are limited to the locked room's loaded sections. Viewpoint resolution uses immutable snapshots on a background worker; live room/hazard/clearance checks occur before selecting a destination.

Movement prefers the existing Wither Impact predictor and one-outstanding-cast confirmation controller, with confirmed Etherwarp fallback when available. It never chooses a route with landing waypoints outside the locked room. It pauses about 700 ms at a reached viewpoint for mob tracking/name tags and map updates. Newly detected mobs interrupt unstarted search movement and resume combat. An already sent Impact or active Etherwarp route finishes confirmation before changing weapons/targets. The server map clear signal similarly waits for active movement before cleanup.

Visited/rejected viewpoints are tracked. One additional coverage pass is allowed; after the loaded viewpoints are exhausted it waits/rechecks for new entities, terrain and map data instead of endlessly casting at the same points. The default `Room Search Timeout` is 90 seconds per full section, configurable from 30 to 180 seconds per section, with a 15-minute total search cap. A five-section room therefore receives 450 seconds at the default, rather than being cut off at the 1x1 allowance. If that expires, it explicitly stops **without clear confirmation**. Finding a mob suspends search and resumes the normal per-target combat timeout. Low health, death, world/room changes, manual input and explicit stop retain their existing behavior. Timeout is a failure/incomplete search, never a successful room clear.

Twenty-two dependency-free policy checks cover official white/green marks, uncalibrated/stale data rejection, connected-room sections, empty-scan wait/search behavior, bounded unconfirmed timeouts, lingering client name tags after a server check, mob reacquisition and multi-floor coverage/visited-point selection. Native build/startup checks do not replace live confirmation that hidden mobs are tracked and killed in a particular room.

## Clear to Blood and larger-room regression checks

See [Clear to Blood](CLEAR_TO_BLOOD.md) for sequential room clears, key pickup, door interaction and arrival behavior. The room coverage harness includes 1x1, 1x2 in both directions, 2x2, 5x1 in both directions and an L-shaped room. It explicitly checks the internal joins, missing-corner exclusion, priority for untouched sections/floors and scaled timeout. A fully supported two-floor 5x1 snapshot produces 9,858 candidate landings and retains the far upper corner; it cannot regress to a first-512 truncation. These checks plus the Blood-run state gates total 25 assertions in the new harness. Live room/server interaction still needs verification.

## Star Mob ESP target identity (November 8, 2026)

When Noamm Star Mob ESP is enabled, Auto Clear reads a copied snapshot of its exact private `starMobs` entity-ID set through a read-only bridge, checked against the pinned 1.3.7 source and JAR. Box3D consumes the glow decisions from that set; it does not identify starred mobs itself. Crit still excludes dead/removed entities, teammates, armor stands, and entities outside the current room. The bridge never enables ESP or modifies its cache. If ESP is disabled/unavailable, the existing nametag fallback remains; an empty enabled ESP set is authoritative and does not trigger guessed starred associations.

Each detected entity now carries a separate starred/defensive classification. Ordinary enemies may interrupt for close defense within five blocks, but do not become room-wide pursuit targets or prevent room exploration solely because they are six to seven blocks away. Pursuit logs record `starred`, `detector`, mob ID, actual target/source positions, and the selected landing goal. Nearby defense and safe intermediate detours can still move away from a visible star temporarily; a visible ESP box alone does not establish line of sight or reachability.

Verified: full JDK 25 build, all existing suites, 59 Auto Clear policy checks (including the starred-versus-defense pursuit boundary), and `git diff --check`. Live ESP-to-pursuit agreement still needs a dungeon run. Private-field compatibility is pinned and must be checked again on upstream upgrades.

## Shadow Assassin retreat fallback (November 8, 2026)

The observed Deathmite fight correctly acquired the Shadow Assassin through `noamm-star-esp`. It attempted retreats as the target closed to roughly four blocks, then stopped at 04:58:13 because the strict firing-distance/visibility ring had no valid landing. Death was logged at 04:58:19. This is a retreat/abort failure, not evidence of selecting the wrong enemy.

Miniboss retreat now first considers a bounded emergency search: 6.5/8/10/13/16-block horizontal rings, up to five blocks above/below target level, same-room loaded safe surfaces, no carpet/slime, and separation of at least two blocks with a minimum six-block final distance and maximum eighteen. Attack line of sight is optional for escape. Each candidate must have a direct targeting witness within the 30-ms client-side search bound. Execution additionally requires exactly one hop and server confirmation; no multi-hop emergency chain is allowed.

When the nearby miniboss has no usable landing (or the bounded candidate-attempt limit was reached), the module remains active to use the existing threat-defense checks and visible, rate-budgeted Claymore beams rather than aborting solely for a missing distance-band landing. Existing mana, packet budget, pending-teleport, health/death, target timeout and cancellation guards remain. This does not guarantee survival or a valid escape in every room.

Verification: full JDK 25 wrapper build, existing suites, 65 Auto Clear policy assertions including wider-but-useful escape distances, insufficient separation and invalid coordinates. Actual emergency landing performance and Shadow Assassin survival still require live testing.

## Repeating miniboss Ice Spray (November 8, 2026)

Ice Spray Minibosses is enabled by default at the user's request. Keep either ICE_SPRAY_WAND or STARRED_ICE_SPRAY_WAND in the hotbar; formatted/reforged display names such as Fast do not affect identification. A living current-room miniboss within a conservative seven-block eye-to-aim distance and collision line of sight can be sprayed before ordinary combat decisions. The wand's current lore supplies mana cost and cooldown; unknown requirements, insufficient mana or active client cooldown skip spraying and preserve normal combat. There is no spam fallback.

A global wand cooldown is latched when a cast is sent and survives target changes and stopping/restarting clear in the same world. Cooldown waiting does not block Claymore attacks, retreat or defensive Wither Impact. Unsent movement planning can be canceled to spray a close miniboss; a pending server-unconfirmed teleport is never interrupted to change weapons. Item switching is budget-gated and settles for 50 ms. Reapplication requires a living in-range visible miniboss, available mana, the lore-derived cooldown and shared traffic budget. Targets are not approached merely to force another spray.

The server Ice Spray mana-use action-bar acknowledgement is logged but does not establish which entity was hit or whether it froze. There is no exposed verified per-mob freeze-expiration API in the pinned integration. Continuous freeze and survival are not guaranteed; movement and defense remain active. Pending acknowledgement metadata clears on stop; world changes reset scheduling. Missing wand leaves existing combat available.

Primary item-data reference: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/items/ICE_SPRAY_WAND.json and the corresponding STARRED_ICE_SPRAY_WAND.json. Both currently list five-second freeze and cooldown; runtime reads the actual held item's lore instead of hardcoding that value.

Verification: full JDK 25 build and existing suites passed, plus new executable scheduling checks covering both IDs, cooldown across target changes, changed cooldown values, mana/range/visibility/client-cooldown gates, pending-teleport exclusion and one-shot/expired acknowledgement handling. Live hit registration, actual freeze/reapplication and miniboss survival require testing.

### Exploration coverage and repeated-landings fix

Room exploration retains sampled actual player positions through combat interruptions. Untouched room sections are prioritized, then horizontal areas with fewer visits, then floors and travel distance. This covers all mapped sections of large rooms without repeatedly choosing stacked ledges in one corner. A completed vantage is retired for the session even when arrival is within tolerance rather than exactly at its planned feet. Exhausting the first candidate pass no longer clears visited history or completed/rejected landing blocks. Coverage does not claim the room is cleared: the dungeon-map clear confirmation is still required. Regression checks cover the 3.25-block arrival boundary, opposite-side selection and distant sections versus nearby upper ledges. Live room coverage still needs an in-game test.
