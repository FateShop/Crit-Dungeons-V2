# Room connectivity and heat map

Targets Minecraft 26.2 / NoammAddons 1.3.7 cheat. This is an optional, disabled-by-default addon feature. Existing packet execution is unchanged.

## Using it

Open `/crit`, then **Modules → Room Connectivity**. Enable the module to scan mapped rooms automatically while you visit them. The module card shows capture/scan progress and has scan and heat-map buttons. Configure it to change scan mode, sample count, opacity, draw distance or automatic scanning. Noamm's `/na` feature settings expose the same controls.

Commands:

| Command | Action |
| --- | --- |
| `/crit connectivity scan` | Enable the module and scan/recheck the current room |
| `/crit connectivity status` | Print progress, landing count and cache status |
| `/crit connectivity cancel` | Cancel current work; suppress automatic retry until room/settings change or a manual scan |
| `/crit heatmap` | Toggle the overlay; enables the module |
| `/crit heatmap on` / `off` | Set overlay visibility |

Puzzle rooms are skipped for both manual/automatic scanning and heat-map matching. Their previously saved scan files stay on disk but are not used for puzzle-room overlays or scores.

Keep an Etherwarp-capable item in your hotbar. The scanner uses its actual range and the planner's geometry settings. Enter a room identified by Noamm and wait for its roof/terrain to load. Scanning does not move you or use items. A first full-pair scan can be very expensive; it runs on a low-priority CPU worker and can be canceled. Capturing Minecraft geometry is incremental on the client thread, with a 2 ms / 16,000-cell work allowance per tick. Neither scoring nor disk access runs in rendering callbacks.

## What the score means

Every valid landing support block in the captured room gets separate incoming and outgoing counts. One outgoing link means a modeled teleport from standing at that block's center to another valid landing. The other block receives one incoming link. Links are directed, unique and exclude teleporting back to the same block. Score = incoming + outgoing.

**Sampled (faster)** is the default. It casts the configured sphere rays plus shallow-angle rays from each landing, retaining valid first-hit landings. Counts are observed connectivity, not exhaustive degree. **Full pair (thorough)** tries every in-range ordered pair using the existing finite-budget visibility validator. This gives better coverage but still cannot prove that every narrow visibility opportunity was found. Both retain the existing unknown-terrain, range, collision and headroom checks. Neither certifies Hypixel behavior.

Only the detected room footprint participates, including its internal connecting strips. Neighboring rooms and unknown geometry do not contribute links. A room must be fully loaded over that footprint before a completed score table is produced. The snapshot extends from world minimum height through the detected roof plus clearance. Capture is capped at 8 million cells, with 20,000 valid landing blocks; reaching a cap stops explicitly rather than saving a partial scan.

Scores guide waypoint selection and candidate-order ties in the current goal-directed dungeon solver. The separate BFS implementation retains strict hop-layer ordering, with connectivity used only within a layer. Direct-goal testing remains first. Lower-score blocks remain available; the score is a search hint and never replaces live edge validation. The fast dungeon solver retains a sparse subset of room waypoints and can refine that subset. A necessary low-degree stepping stone can still be used. Scores from every matched room in the dungeon are supplied for matching Etherwarp rules and scan settings. A saved room identity can supply ordering hints before a visit; every actual teleport edge still passes the live geometry validator. Terrain changes queue local landing checks while keeping score estimates in memory; actual route edges always undergo geometry validation. Scores improve ordering rather than supplying an entire precomputed route graph.

## Reuse and invalidation

Completed tables are saved under the instance's `config/CritsAddons/etherwarp-connectivity-v1/` as compressed binary files. Room-relative coordinates let identical translated geometry reuse a scan. A SHA-256 key covers the entire clipped room geometry, shape/collision rules, range, eye/body dimensions, visibility budget, scan mode, sample count and format/version contract. Different room rotations may require separate first scans; each orientation is retained once scanned. Room names alone never authorize cache reuse.

All valid saved scan tables preload into a resident memory library when the feature is enabled and on world/dungeon entry, using a separate background I/O worker. Scoring cannot block preloading. The library survives room changes and new dungeon runs. Room transitions do not clear completed scores or reread their files. Status reports resident scan/landing counts and how many room placements are retained in the current dungeon. The client log records preload duration; no fixed one-second guarantee is assumed.

A small `.room` identity index associates the saved table with Noamm's room cores, orientation, footprint, height, target version and Etherwarp settings. As Noamm identifies rooms, their scores are translated into this dungeon's coordinates, including rooms not yet visited. Identity matches provide ordering hints and queue individual landing-surface checks for the heat map. They do not authorize a teleport or establish terrain validity without those checks. Unknown rooms cannot be placed before Noamm identifies them. Older `.gz` tables remain compatible and preload immediately, but need one successful geometry match to create their identity index; matching tables skip the visibility scan.

Within a dungeon, completed room bindings, overlay surfaces and scores stay retained after leaving the room. Returning to unchanged loaded chunks reuses them immediately. Only bounds and weak chunk references are retained for validation, so the cache does not pin every captured terrain array or unloaded chunk in memory. Replaced or unloaded chunks hide and queue only their own supports. Other chunks stay colored; unknown chunks never draw overlays. Changed settings exclude incompatible bindings. A geometry fingerprint match reuses the in-memory table before trying disk.

A block update no longer cancels the room scan or removes the whole heat map. Only scored landing supports near that block, including supports whose headroom may have changed, are hidden and queued for live geometry checks. The queue coalesces repeated updates and versions requests so an older check cannot restore a block after another change. Unchanged surfaces remain visible. Checks use tiny immutable snapshots with a 1.5 ms / 16-iteration per-tick work allowance, spread across retained rooms with priority for your current room. Nearby cached supports are checked first, and changed supports jump ahead of cache warmup work. They validate support collision and body clearance using the existing landing validator, then redraw the actual collision top or leave a non-landable block uncolored. Unloaded blocks defer their check.

Cached room overlays begin appearing as individual support checks finish; they no longer wait for a full-room visibility scan. Existing overlays also remain during a manual connectivity rescan. Terrain updates during an initial scan are recorded and locally checked when its result arrives instead of repeatedly restarting the scan. The module reports colored-support and pending-check counts. Rate-limited client log messages identify changed block coordinates, old/new blocks, queued landing checks and whether a background scan continued.

The colors remain estimates from the saved connectivity scan. Local surface checks update whether/where a block can be colored; they do not recompute incoming/outgoing degree for every ray affected by an occluder. Use an explicit rescan to refresh those counts after substantial terrain changes. Actual route edges always use their own geometry validator.

World/dungeon-run changes clear only world-coordinate placements and chunk guards; room-relative scan tables and identity lookups stay in memory and are mapped again as the new rooms are identified. Disabling cancels work and clears placements without erasing the scan library. Corrupt/incompatible files are skipped during preload. Only finished tables are saved with atomic replacement where supported. Disk-save failure leaves session results usable and is reported. Canceled partial scans are not published.

## Heat map

Red means zero/fewer observed links, green means that block's room maximum total connectivity, with a linear gradient between them. Equal positive scores appear green; an entirely isolated room appears red. Only valid landing supports from a completed scan with a current geometry/chunk validation are colored. Retained rooms can render within the selected distance, even after leaving them. Unscanned, unknown and non-landable blocks are left uncolored.

The overlay draws a thin translucent layer just above collision-shape top surfaces. It uses upstream `Render3D.renderBoxBounds(..., phase=false)`, the depth-tested `FILLED` pipeline, and a configurable distance limit. Walls occlude it. It does not use the through-wall pipeline. Scores are normalized per room and are not probabilities of server acceptance.

## Verification

`gradlew.bat build --console=plain` runs the existing core, map, travel and Auto Clear tests plus 237 connectivity assertions plus 217 local-overlay checks: directed counts on asymmetric geometry, sampled degree conservation, zero-score handling, geometry/rule/mode fingerprint changes, disk round-trip/corruption, cancellation, 200 ranked-search comparisons against an independent shortest-hop oracle, all-file preloading, identity-index lookup, multi-room score retention, dirty-room isolation, compatible-rule filtering, and preserving the resident library while resetting dungeon-coordinate bindings, local support/headroom invalidation, repeated-update coalescing, stale validation rejection, deferred unknown terrain, progressive cache display, and chunk-local removal. The overlay tests include 200 independent coordinate-oracle comparisons.

The synthetic hub fixture drops from 101 expanded nodes to 2 while retaining two hops. This tests ordering and is not a measured dungeon speedup. Actual capture time, first-scan cost, reuse benefit, visual occlusion and Hypixel teleport behavior require in-game verification. No global optimality or speed multiplier is claimed.
