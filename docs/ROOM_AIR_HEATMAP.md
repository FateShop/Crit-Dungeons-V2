# 3D room openness and Wither Impact movement

Implemented for NoammAddons 1.3.4 / Minecraft 26.2, November 10, 2026.

## Controls

- `/crit airmap on`, `/crit airmap off`, or `/crit airmap` to toggle.
- Modules → Room Connectivity → **3D air map**.
- Configure Room Connectivity for **Show 3D Air Heat Map**, distance, vertical range and point spacing.
- Existing `/crit heatmap` and **Heat map** remain the separate ground connectivity overlay.

Each score uses a one-block grid throughout the identified room's complete footprint and captured height, including multisection and irregular rooms. Puzzle rooms are skipped. Solid cells and points without two empty collision cells of headroom are excluded. Scoring does not depend on the display spacing.

## What the colors mean

The score is 70% local open volume and 30% nearby same-height connections:

1. Count known empty collision cells inside a sphere of radius 2.5 blocks, diameter five blocks. Unknown cells and cells outside the room count as closed.
2. Check neighboring points within three blocks horizontally, at the same height. Both their feet and head cells must be empty, with a locally clear two-cell-high connection from the source.
3. Combine those fractions into a stable absolute score from 0 to 100. Red means cramped; green means spacious. A two-cell vertical pocket scores much lower than an open room or a sphere of open air.

Ground scores still use the original directed Etherwarp connectivity scan. The new values do not overwrite or renormalize them. Air openness is a geometric preference, not a count of server-accepted Hyperion links. It does not establish reachability, mana availability, entity clearance, safe falls or the server's ability cooldowns.

## Display and performance

Points are small translucent cubes with depth testing enabled. Walls hide them. Default spacing is two blocks, distance 20 and vertical range six; spacing one shows every nearby grid point. Drawing is capped at 3,000 points, prioritized in horizontal rings with nearby heights first. Draw candidates are cached for up to 250 ms when the player stays in the same block.

Room capture advances with a one-millisecond / 8,000-cell allowance per client tick. Free-space scoring and disk work run on a low-priority CPU worker. This layer performs local occupancy checks, not millions of room-wide visibility rays. Ground connectivity scanning remains independent and can still be expensive.

Known fully loaded rooms are queued with the current room first. Scores remain resident across room transitions, with a separate 64 MiB score-data limit. Terrain changes invalidate affected room scores and trigger a debounced recapture; unloaded or Bobby-only chunks are not treated as known terrain. Unknown rooms cannot be scanned before the server supplies them.

Compressed caches live under the selected instance's `minecraft/config/CritsAddons/room-air-openness-v1/`, one terrain-fingerprint `.air.gz` file per geometry. A new run captures the loaded terrain and validates its fingerprint before reusing saved air scores. Ground cache files remain unchanged. This is not an unconditional instant preload of air scores for unidentified rooms.

## Clearing movement

For ordinary targets, Auto Clear prefers a real predicted Wither Impact displacement even when already in attack range. It uses Noamm's pinned ten-block predictor, tests more horizontal and vertical directions, and prefers final attack points within four blocks of the mob. Longer approaches may need intermediate progress casts before reaching that band. Air openness breaks ties between otherwise useful safe candidates.

Air destinations no longer require a solid block directly beneath them. They require clear player space, real loaded terrain, the same room, NPC exclusion, hazard checks, and an unobstructed drop of at most three blocks onto a full supporting footprint. This bound ensures a delayed or rejected next cast does not leave the route dependent on another midair teleport. Grounded healing and key-pickup checks retain their support requirement.

Movement casts have no added 250 ms combat interval or extra idle tick after confirmation. A weapon change still precedes its click by one client tick. The shared 100 ms and one-second packet limits remain, and each movement cast waits for server landing confirmation before the next one. This is not a burst of speculative Hyperion packets and does not guarantee literal server-side zero-tick processing.

When targets are absent, room coverage uses Etherwarp to inspect unvisited areas. Detection of a target returns control to combat. Etherwarp also remains the fallback if geometry offers no useful safe Hyperion approach. Minibosses and Fels keep LCM combat. When no safe moving blast exists within range, a grounded attack can still occur; constant movement cannot be guaranteed in every layout.

Room coverage starts after 250 ms without targets, waits 150 ms after a confirmed search-position arrival, and retries an abandoned search candidate after 50 ms. Newly detected mobs interrupt those idle waits once any pending movement finishes confirmation. Rejected candidates, packet limits, search timeouts and the official map-clear requirement remain in effect. These are client pacing targets, not server processing guarantees.

## Verification

`gradlew.bat build --console=plain` runs the pure movement and new air-score geometry tests, plus existing planner, map, combat, packet-budget and camp harnesses. Fixtures cover an open sphere, two-cell pocket, open horizontal plane, missing headroom, unknown boundaries, cancellation and immutable scores. In-game rendering, live scan latency and Hypixel acceptance require testing after restarting into the installed JAR.
