# Developer restart commands

Windows / Prism Launcher support for this addon. Commands are local Fabric client commands.

| Command | Behavior |
| --- | --- |
| `/crit dev restart check` | Validate Prism executable, instance identity and helper execution without shutting down or launching anything. |
| `/crit dev restart` | Shut down normally, install any staged addon after Java exits, then launch the same Prism instance. |
| `/crit dev restart hypixel` | Restart the same instance and pass `--server mc.hypixel.net` to Prism. |
| `/crit dev status` | Report the latest check/restart status and log location. |
| `/crit dev test m3` | Enter SkyBlock, warp to Dungeon Hub, approach Mort, select Master Mode / Floor III / Confirm, then hand off to Blood Rush after the M3 start signal and initial loadout. |
| `/crit dev test stop` | Stop the M3 entry/setup controller. |
| `/crit dev control on` | Arm the local file bridge for one hour. |
| `/crit dev control off` | Disable the local file bridge. |

The running game directory identifies the instance folder ID. Its display name is not used. The implementation supports `instances/<id>/minecraft` and `instances/<id>/.minecraft`, verifies `instance.cfg`, and finds Prism in its process ancestry or standard Windows installation locations. Unsupported installations fail explicitly and keep Minecraft open.

The external helper is necessary because the mod cannot keep running after Minecraft exits. It is extracted from the JAR to `minecraft/config/crits-addons/dev/restart-prism.ps1`. Each invocation creates a uniquely named log and handshake files in that directory, with the addon build recorded in its log.

The helper validates its paths and instance, obtains a handle for the specific game process, and reports readiness. Only then does the mod authorize the helper and invoke Minecraft's normal shutdown. The helper waits up to 120 seconds for exit, installs a staged addon if present, allows 1.5 seconds for Prism to release the instance, and submits a new launch through Prism's documented command-line interface. It never force-kills Minecraft. Missing helper readiness, script restrictions or validation failure prevent client shutdown.

The helper has no startup task, scheduled task, account credentials or automatic retry loop. Restarting alone does not start an M3 dungeon or autonomously modify addon code. Existing auto-start Clear to Blood and Blood Camp settings still govern behavior after a dungeon begins. Hypixel joining depends on the existing Prism account session and server availability; authentication prompts require the user.

## Supervised local test bridge

The bridge is inactive unless `minecraft/config/crits-addons/dev/control-until.txt` contains a future ISO instant no more than two hours away. `/crit dev control on` writes a one-hour lease. An explicitly authorized local developer can write the same lease to arm a supervised session. It does not open a network socket or accept arbitrary commands.

Submit `request.json` atomically in that directory with `id` (canonical UUID), `action`, `issuedAt` (ISO instant within 60 seconds), and `build` (exact running build). The heartbeat uses Fabric's client tick so it remains available at the main menu. Fixed actions are `connect-hypixel`, `status`, `restart`, `restart-hypixel`, `restart-check`, `skyblock`, `dungeon-hub`, `queue-m3`, `ready`, `blood-start`, and `stop`. Unknown actions, expired requests, stale builds and duplicate request IDs are rejected. Requests are claimed and archived before dispatch so a restart cannot replay them. `status.json` contains a timestamp, running build, controller phases, room, health, location and last request result. It does not include login tokens or credentials.

`queue-m3` uses the requested real menu flow rather than a `joininstance` shortcut. It sends `/skyblock` if needed, then `/warp dhub`, waits for Noamm's Dungeon Hub location, and uses the screenshot's vicinity (-61.5, 123.5, 3.5) for Mort approaches. Mort's body can have an anonymous profile name. The controller resolves the named hologram to an NPC UUID-v2 body at the same coordinates (or under an elevated hologram), rather than a nearby real player. It looks for Mort's actual entity, uses loaded collision-free supports around him, excludes his occupied column, and tries up to ten alternative supports/interactions. Movement uses existing confirmed Etherwarp execution and shared packet limits. A non-solo party is refused instead of queuing other people into a test.

Menu selection inspects the current server menu title, item names and lore. The observed server keeps the title `Catacombs Gate` after switching modes and labels M3 `MM The Catacombs - Floor III`. The observed `Undersized party!` screen is a solo confirmation: its item says `Your party: Solo` and `Click to play anyway!`; that specific item is accepted as confirmation. Normal F3, other floors and Party Finder are not selected. Unexpected menus are logged and time out rather than being blindly clicked. Entering a different dungeon is rejected. Once M3 has actually started and initial loadout automation is finished, the controller hands off to Blood Rush. Existing Blood Camp configuration and recorded-profile validation remain in charge at Blood arrival. The observed solo Master Mode III menu flow and dungeon-start handoff have been verified in live runs. Unknown menu labels and different party restrictions can still require a focused follow-up fix. Combat outcomes are recorded in `LIVE_M3_TEST_2026-11-10.md`.

The setup controller has a three-minute total timeout. Each `queue-m3` request starts one setup attempt; the external developer supervises failures and explicitly requests subsequent attempts. It does not recursively queue runs or patch its own code.

Prism documents `--dir`, `--launch` and `--server` in its [command-line guide](https://www.prismlauncher.org/wiki/getting-started/command-line-interface/). The installed Prism 10.0.5 help was also inspected.

## Verification

The full Gradle build and existing regression harnesses pass. The new pure Java checks cover exact instance IDs, paths with spaces, isolated process arguments, validation-only mode, missing metadata, invalid process IDs and unsupported IDs. The real PowerShell helper's validation-only mode passed against this machine's Prism `26.2` instance, and rejected a path-traversal instance ID. Live checks subsequently verified normal shutdown, staged installation after game exit, automatic Prism relaunch, and Hypixel reconnection. Hub navigation and Mort interaction were also verified in game. Full M3 combat and Blood Camp results are tracked separately; menu-policy fixture passes are not evidence of a completed dungeon run.

## Installing builds during a live test

Never overwrite the loaded addon JAR while Java is running. The JVM can lazily load classes later using cached JAR offsets; overwriting the file caused a reproduced `Failed to load class file for DeveloperRestart` error. Restoring the exact original runtime JAR recovered the restart/check command.

Copy a new build to `minecraft/config/crits-addons/dev/staged/Untitled-1.0.jar`, then request restart. The restart helper validates the staged SHA-256 before shutting down, waits for the old game process to exit, backs up the active JAR, copies the staged JAR into the exact running instance's mods folder, verifies the installed hash, then invokes Prism. The helper logs `STAGED_UPDATE_INSTALLED` and `LAUNCH_SUBMITTED`; the new heartbeat/log build ID confirms which version actually loaded. A one-time bootstrap worker exists in `scripts/dev-bootstrap-stage.ps1` for updating an older runtime helper; normal tests use the bundled helper.
