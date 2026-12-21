# Crit Addons reorganization and verification

December 12, 2026 · Minecraft 26.2 · NoammAddons 1.3.7 cheat · Java 25

## Result

The supplied folder had no Git metadata. The local main branch starts at 0077250 with all 230 supplied files, tagged recovery/pre-gsd. Compare against this snapshot with `git diff recovery/pre-gsd..HEAD -- src docs build.gradle.kts gradle.properties`. Restore an individual original file with `git restore --source=recovery/pre-gsd -- path/to/file` only after saving later work. No remote was added, nothing was pushed, and no launcher instance was modified.

The original 1.3.6 build passed with the Gradle 9.5.1 wrapper and Microsoft JDK 25.0.1. The earlier 1.3.4 guide was outdated. The [integration review](../.planning/codebase/INTEGRATIONS.md) identifies the 1.3.7 release, its SHA-256, reflected data and mixin contracts. Both the release download and the Gradle-resolved JAR matched the published digest. NoammAddons remains separate.

## Changes by subsystem

| Area | Implementation and rationale |
| --- | --- |
| Startup and UI | Untitled wires shutdown and an opt-in ClientPreview. Removed the setLevel greeting mixin and its registration. Kept the Automatic Sprint feature and HUD despite its template class name. |
| Commands | CritCommands owns /crit and registers utility, map, dungeon and Etherwarp builders. The menu shortcut and clear status share handlers. A source comparison found all 87 registration expressions, action lists and numeric bounds in order. |
| Dungeon workflows | DungeonTasks shares the ordered five-owner stop prefix. Menu cancellation and server warnings retain distinct cleanup. The narrower clear command stays separate. Removed write-only camp state, factored doorway counts and simplified landing fallback selection. |
| Route planning | EtherwarpReport owns status, map and route output. The live check now subtracts measured eye height to match the upstream fallback. The original connectivity fingerprint marker remains part of the cache schema. |
| Reliability | The journal drains pending records for up to two seconds on shutdown. The preview requires the intended screens and a record for its own run and build. Repaired mixed encoding in HUD text and the Garden formatting-code expression. |
| Build | Shared Gradle setup runs six executable suites through test. Check and build run archive inspection. Captured manifest inputs and the license suffix during configuration to remove Gradle execution-time project access. |
| Documentation | [Architecture](ARCHITECTURE.md), [workflow](../AGENTS.md), [setup](../README.md) and [GSD maps](../.planning/codebase/STRUCTURE.md) describe package boundaries and current contracts. Earlier dated reports keep their original evidence. |

The audit covered Java policy and mixin code, Kotlin features and services, command and screen paths, assets, launcher helpers, tests, saved fixture, build and guides. See [conventions](../.planning/codebase/CONVENTIONS.md) and [baseline risks](../.planning/codebase/CONCERNS.md). The code remains one Fabric artifact. Moving category-bearing packages would affect discovery, and changing the archive name would break the staging helper. Retained the existing public policy methods exercised only by tests and the hidden delegated settings. The ImGui binding, LWJGL adapter and three native artifacts serve distinct platforms. DevAuth is runtime-only.

## Verification evidence

| Check | Observed result |
| --- | --- |
| Original build | 16 tasks executed, 2m 50s. The original test task omitted dungeonClearTest, though check included it. |
| Clean build and replay | `gradlew.bat clean build replayEtherwarpFixture --warning-mode all` passed all 19 tasks in 23s. The final build ID was 1.0+a5d4a431114c. |
| Suites | Etherwarp core reported 100 checks including 200 randomized comparisons. Dungeon map reported 1,037 checks, Auto Clear policy 88 and camp profiles 22. Blood Camp controller and Master Mode suites passed. See [test map](../.planning/codebase/TESTING.md) for additional harnesses. |
| Fixture | The 304,150-cell saved room yielded two steps in both the core run and standalone replay. The latter took 504 ms and returned ROUTE_FOUND_UNVERIFIED. The replay is evidence for this input only. |
| Archive | AddonArchiveTest compared exact names against addon-discovery.json, checked INSTANCE fields, 17 features, 18 services, one provider, zero custom menus, seven mixins, packaged resources, five ImGui JARs, upstream variant and private member names. |
| Development launch | `gradlew.bat test runClient -PcritMenuPreview=true` ran all six suites and exited successfully in 36s. Logs showed 1.3.7 and the matching addon build ID. The scanner initialized, map gestures passed at 1600×1000 and 1000×660, 1,000 scaling transitions passed, the HUD stayed passive and a fresh incident was written. |
| Configuration | Compared 115 declaration matches across the 15 category source files with the recovery tree. The generated development config contained 16 prefixed features plus Automatic Sprint, and six prefixed HUDs plus Sprint Status. No personal instance settings were migrated. |
| Review | Independent source review confirmed command parity, stop order, landing flags, variant hash and bridge signatures. It identified skipped UI checks and insufficiently specific discovery assertions. The strengthened checks passed on the final build. |

The resulting runtime JAR is **build/libs/Untitled-1.0.jar**, SHA-256 `60c39c92add08a811eb92785dd274d2ede3bc2119238b33420789223f4007381`. A later build can produce a different digest.

## Limits and remaining work

- The development profile returned HTTP 401 for account services. Realms, profile keys and upstream API authentication were unavailable. Optional integration classes were absent. No addon scanner or required mixin failure appeared.
- No authenticated dungeon, live packet confirmation, real server timing, Prism restart or third-party macro was exercised. Manual in-world checks still include repeated toggle and world transitions, changed settings across restart, keybinds, command execution and HUD editing. The preview tests input and rendering off-world.
- Large gameplay state machines still have reciprocal dependencies between room travel, combat and planning. Changes to their sequencing require recorded scenarios or world tests. Some UI consumers still parse status strings. Favor typed outcomes and smaller policies in future changes.
- Java 25 warns about Unsafe access in the category mixin. Private upstream APIs remain version-sensitive. A Kotlin safe-call warning remains in InteractiveDungeonMap because startup may invoke disable before the GUI is initialized. Loom warns about OneDrive projects.
- Use [GSD state](../.planning/STATE.md) to resume and review the archive before starting a new milestone. The machine-local GSD installation is ignored by Git.
