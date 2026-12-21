# Crit Addons architecture

One Fabric client artifact owns the addon. NoammAddons owns scanning, event dispatch, settings and HUD persistence. Keep the mod ID, namespace, entrypoint and archive stable for saved data and launcher scripts.

## Dependency direction

1. Java policy in autoclear, bloodcamp, dungeonmap, etherwarp/core, dev and mastermode operates on values and snapshots. Keep game classes and renderers out. Test new rules here first.
2. Kotlin adapters in those domains read the client and upstream. Capture game state on the client thread. Workers receive immutable inputs. Recheck world identity and cancellation before accepting results.
3. Feature objects in features/impl own settings and lifecycle. MASTERMODE, MISC and UNTITLED correspond to package segments. Keep the abstract countdown base under the scanner-excluded lib tree. Avoid feature access during construction.
4. CritCommands composes utility, map, dungeon and Etherwarp branches. Only the root implements ICommandProvider. UI and commands call the same feature operations. Keep dev/ClientPreview opt-in.
5. Java mixins provide required hooks. Keep their manifest synchronized and treat private upstream members as version-sensitive.

## Ownership and change review

The map delegates execution to DungeonRoomTravel. Clear-to-Blood coordinates room clearing and optional camp handoff. EtherwarpPathFinder owns the search and route lifecycle. Do not start a second loop from a screen. Inspect the stop path, world reset, task HUD and journal for every state transition. Menu cancellation, server warning and clear-only commands have different scopes.

The current coordinators still have reciprocal references. For future changes extract pure policies and read-only views before introducing more feature-to-feature imports. Prefer small changes with replayable evidence. Never move a class based on import count alone.

See the [baseline maps](../.planning/codebase/STRUCTURE.md), [risks](../.planning/codebase/CONCERNS.md) and [verification guide](../.planning/codebase/TESTING.md). Current changes supersede baseline paths.

## Garden

The impl.garden package exposes Garden Assistant and Macro Relaunch through the NoammAddons category mixin. The separate Crit menu excludes that package. GardenAssistant owns scoped observations and rendering. The garden package contains the catalog, calculations, guide screens and anonymous on-demand market lookup. See [Garden](GARDEN.md).
