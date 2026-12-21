# Crit Addons

A client-side Fabric addon for Minecraft **26.2**. It adds a dungeon map, Etherwarp planning, room and Blood workflows, Master Mode indicators and a task HUD to NoammAddons.

[Garden HUD and visitor guide](docs/GARDEN.md)

## Install

Use Java 25, Fabric Loader 0.19.5, Fabric API 0.161.0+26.2 and Fabric Language Kotlin 1.14.2+kotlin.2.4.21. Install [NoammAddons 1.3.8 for 26.2, cheat variant](https://github.com/Noamm9/NoammAddons/releases/download/1.3.8/NoammAddons-1.3.8-26.2-cheat.jar) separately. The other variants share the mod ID.

With the client closed, put **Untitled-1.0.jar** alongside those dependencies in the instance's mods folder. Keep one runtime copy of each mod. The sources JAR is for development. The legacy addon ID and archive name preserve compatibility with settings and launcher scripts.

## Build and verify

Select JDK 25 in JAVA_HOME. From PowerShell run

```powershell
.\gradlew.bat clean build
.\gradlew.bat replayEtherwarpFixture
.\gradlew.bat runClient -PcritMenuPreview=true
```

The runtime artifact goes to **build/libs/**. The test task runs six suites. Check and build also inspect the assembled JAR against the discovery fixture. The optional client preview requires OpenGL, writes screenshots under run/screenshots and exits automatically. It does not join a server.

## Controls

Open `/crit` for the Dear ImGui menu, with module cards, the Etherwarp planner, and a separate
settings drawer. See [the menu guide](docs/CRIT_MENU.md) for controls and renderer requirements.

Open `/crit map` for the **Interactive Dungeon Map** and enable its default **M** keybind.
Left click calculates and runs a route to a room; Ctrl+left travels there and starts Auto Clear
after confirmed arrival. Shift+left selects only. See [the map guide](docs/INTERACTIVE_DUNGEON_MAP.md).

**Dungeon Auto Clear** is available from the menu or `/crit clear start`. It targets loaded starred
mobs in the current room, selects a Wither Blade / Dark Claymore automatically, and uses ranged mage
beams with configurable miniboss standoff. See [the Auto Clear guide](docs/DUNGEON_AUTO_CLEAR.md).

The Etherwarp planner is under the **UNTITLED** category in `/na`.
Enable **Etherwarp Path Finder**, hold an Etherwarp-capable item, select a target with
`/crit etherwarp target` (or append `x y z`), then use `/crit etherwarp calculate`.
Use `/crit etherwarp route` for every step's coordinates, aim point, yaw, pitch, and predicted landing.

Dungeon routes use goal-directed room waypoints and remain **UNVERIFIED** because visibility sampling, bounded client-world
data, and Hypixel server mechanics are not complete proofs. Automatic packet execution starts only when explicitly requested with `/crit etherwarp run`.

See [the feature guide](docs/ETHERWARP_PATHFINDER.md) for settings, architecture, tests, limitations,
installation, manual Hypixel verification, and a complete changed-file manifest.
Explicit automation is available with `/crit etherwarp run`; `/crit etherwarp stop` cancels it.
The runner uses server-facing sneak/look/use packets and server landing confirmations while preserving your camera.


### Room connectivity and heat map
Enable **Room Connectivity** in `/crit` > Modules to learn room-local incoming/outgoing Etherwarp links and prioritize useful stepping stones. `/crit connectivity scan` scans the current room; `/crit heatmap` toggles a depth-tested red-to-green overlay. Completed scans are cached after geometry/rule validation on each visit. See [the connectivity guide](docs/ROOM_CONNECTIVITY.md) for scan modes, controls and limits.

### Dungeon guides

See [fast dungeon pathfinding](docs/FAST_DUNGEON_PATHFINDING.md) for room-corridor waypoints, the 500 ms target, bounded corridor refinement and measured verification.

Use `/crit clear blood` for the sequential room-clear/key/door run that stops at Blood. See [Clear to Blood](docs/CLEAR_TO_BLOOD.md) for controls, large-room coverage and verification limits.

Optional **Blood Camp** takes over after successful Blood arrival. It is disabled by default and requires a recorded room-relative profile and LCM setup. Start with `/crit camp`; follow the exact [Blood Camp setup and verification guide](docs/BLOOD_CAMP.md). Recording commands remain available for stage-2 in-game validation.

See [Clear All](docs/CLEAR_ALL.md), [room loadouts](docs/ROOM_LOADOUTS.md), [secret routes](docs/SECRET_ROUTES.md), [Master Mode](docs/MASTER_MODE.md), [Task Status HUD](docs/TASK_STATUS_HUD.md) and the [server warning stop](docs/AUTOMATION_SERVER_GUARD.md). Check server rules before using automation. A local replay cannot establish live acceptance.

## Development

Read [AGENTS.md](AGENTS.md), [architecture](docs/ARCHITECTURE.md), [feature inventory](.planning/codebase/STRUCTURE.md) and [GSD state](.planning/STATE.md). Historical guides and dated reports record earlier tests. The [current integration map](.planning/codebase/INTEGRATIONS.md) lists the release hash and version-sensitive hooks.

## Garden in NoammAddons

Open /na → Garden. See [Garden setup, sources and limitations](docs/GARDEN.md) for profile confirmation, logbook scans, soil masks, per-block overlays and upgrade estimates.
