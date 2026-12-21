# Interactive Dungeon Map

The M map includes a **Clear to Blood** button at the top of the right sidebar. It starts the existing room-by-room Blood controller from the player's current room, regardless of room selection, and closes the map on a successful start. Existing equipment, health, mapped-room and route checks still apply. The button is disabled outside a dungeon, in the development preview, or while that controller is already running.

A dedicated Dear ImGui map using NoammAddons **1.3.7 / Minecraft 26.2 / cheat** room data. It opens as a centered overlay at 80% of the game window's width and height, with translucent background panels and light world dimming. Left click travels to a selected room; Ctrl+left travels and then clears it; Shift+left selects without acting.

## Open and configure

- Run **`/crit map`** to enable the feature and open it. After that, **M** opens it while no other screen is open.
- Alternatively open `/crit` → Modules → **Interactive Dungeon Map** → Open map.
- Rebind **Open Map Key** in the module's configuration drawer under Controls, or through `/na` → UNTITLED. Click the binding button and press a key or mouse button. Escape cancels capture; Backspace/Delete clears the binding.
- The opening keyboard binding or Escape closes the map. If opened using a mouse binding, Escape closes it and left clicks remain available for room selection.

The discovered feature is disabled by default. The explicit open command/button enables it through the normal feature lifecycle; Noamm persists enablement and settings. It does not open automatically on startup. Display settings control room names, doors, and player markers. There is no new HUD or second configuration file.

## Clicks

| Input | Current behavior |
| --- | --- |
| Left click | Resolve a landing block, calculate a route, close the map, and execute the route |
| Shift + left click | Select the room and show details without moving |
| Ctrl + left click | Travel as above, then start Auto Clear only after confirmed arrival in the selected room |

Ctrl takes precedence if Ctrl and Shift are both held. Right/middle clicks and Alt+left click do not select rooms. Modifiers are read from the original mouse-down event, so releasing a modifier before the next rendered frame does not change the gesture.

The details pane shows the selected room's detected name, type, state, secrets, crypts, room-section count, and anchor X/Z. Purple outlines mark selection; green outlines mark the current room. Player markers show your position and loaded dungeon teammates. Hover tooltips provide room information.

Hit testing uses each actual room cell, including connectors belonging to multi-section rooms. Empty corners of L-shaped rooms, door cells, and unknown cells are not clickable room hitboxes. Visible room data follows the existing scanner and its map-reveal setting; no unseen room geometry is invented. Outside dungeons the screen shows an empty-state message.

Opening this map cancels existing map travel. Opening any screen retains the existing behavior that stops Auto Clear / an active Etherwarp run. A valid travel click closes the map before starting navigation. `/crit map stop` cancels travel, and `/crit clear stop` also cancels a pending travel-and-clear request. Manual movement, attack/use/jump, hotbar changes, disabling required modules, world/run changes, death, and navigation failures cancel the request.

## Travel and clear

Travel selects an Etherwarp-capable hotbar item automatically, temporarily enables the planner if needed, and restores the original slot/enabled state on completion or cancellation. Plain travel does not require Mage or combat weapons. Ctrl+left prechecks the normal Auto Clear requirements: Mage, a Wither Impact blade (Hyperion/Astraea/Scylla/Valkyrie), Dark Claymore, and an Etherwarp item.

Room map anchors have no floor Y. Destination search therefore reads the existing immutable terrain cache, incrementally requests loaded room sections, and resolves actual supported landing surfaces off the client thread using the same landing validator/settings as the Etherwarp planner. It prefers floors near the player's height, searches only columns within the selected room's actual sections, rejects outside-roof surfaces using Noamm's roof metadata, and requires a recorded ceiling if roof metadata is unavailable. Loaded candidates also reject known fluid/damage blocks. Unrecorded/unloaded terrain is not invented; the request reports when no usable destination is available. A discovered map room alone does not prove its terrain or a path is available.

Routes use the existing **confirmed-hop** runner, recalculating aim from actual server landings. No additional fixed inter-hop cooldown is introduced. The earlier speculative hop-2 confirmation failure is why map navigation does not batch predicted hops. Only full route completion plus actual membership in the selected room permits the Ctrl+left clear handoff. Crossing the room mid-route, a timed-out hop, or a route failure cannot start clearing. Clicking the room already containing the player is a zero-hop arrival.

On a clear handoff the live terrain cache and original hotbar/planner baseline transfer to Auto Clear without disabling/re-enabling the planner. That clear session also uses confirmed movement. Manual `/crit clear start` retains its existing movement-mode behavior. Room travel is limited to eight rejected destination candidates and sixty seconds overall; it does not retry a timed-out teleport.

## Integration points

- `InteractiveDungeonMap.kt`: discovered feature, keybind, immutable room snapshots, selection, and world/run cleanup.
- **`InteractiveDungeonMap.select(viewEpoch, cell, gesture)`** validates feature/dungeon state, epoch, room existence, and cell identity. `dispatch(selection)` starts travel or travel-and-clear after the current ImGui frame ends; Shift remains selection-only.
- `DungeonRoomTravel.kt`: auto-discovered `ISelfInit` service, dormant until a click request; owns equipment/planner state, destination-worker cancellation, route execution, arrival checks, and Auto Clear handoff.
- `DungeonRoomLandingSelector.java` / `DungeonRoomTravelPolicy.java`: pure landing selection and confirmed-arrival gating.
- `DungeonMapScreen.kt`: full-screen layout, room/door rendering, native mouse-down modifier capture, room details, and shared ImGui input forwarding.
- `DungeonMapLayout.java`: renderer-independent grid geometry, accurate hit testing, modifier classification, and world-to-map projection.
- `CritImGuiSurface.kt`: the main menu and map share the existing ImGui context and framebuffer backend.

Room IDs use mapped world anchors instead of display names. Selection is cleared on world changes, dungeon-run changes, disabling the feature, or removal of the selected room from the current snapshot. Epoch checks reject stale clicks from a previous world/run.

## Verification

`./gradlew.bat build` runs the existing planner/combat checks and `dungeonMapTest`. Map checks include joined/L-shaped rooms, ignored doors/unknown cells, half-open boundaries, immutable frame data, modifier combinations, world-position projection, and 1,000 randomized comparisons against an independent explicit room-shape oracle. Travel checks cover confirmed-arrival/clear gating, failed routes and intermediate crossings, room-column restrictions, roof exclusion, unknown headroom, obstruction, cancellation, and rejected-goal fallback.

The explicit `-PcritMenuPreview=true` development launch displays a labelled example map at 1600×1000 and 1000×660, then the non-dungeon empty state. At each size it constructs native Minecraft mouse events and verifies all three gestures, combined Ctrl+Shift priority, ignored door/unknown/right clicks, and selection of another room inside an L-shaped room's bounding rectangle. The final selected Shift+left gesture is captured in the screenshot. Example data is only available through that development JVM flag; it is never injected into the live scanner. This verifies frontend input routing, rendering, and resizing, not live-server map completeness. In-game verification should cover actual room data, the default/rebound key, all click types, joined rooms, unknown rooms, and world/run resets.

Pinned upstream references:

- [DungeonScanner](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/utils/dungeons/map/handlers/DungeonScanner.kt)
- [Room identity](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/utils/dungeons/map/core/UniqueRoom.kt)
- [Keyboard binding pattern](https://github.com/Noamm9/NoammAddons/blob/1.3.7/src/main/kotlin/com/github/noamm9/features/impl/dev/ClickGui.kt)
