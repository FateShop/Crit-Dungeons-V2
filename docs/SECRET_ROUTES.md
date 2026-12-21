# Secret routes attached to map targets

Each saved target owns an ordered route. Shift + left click on its room travels to target 1, runs its route, travels to target 2, runs that route, and continues in recorded order. Existing targets without steps continue to work. Left click and Ctrl + left click keep their existing behavior.

## Recording commands

Stand in the identified room. Create a target with `/crit map target add` first, then attach steps by target number:

```text
/crit map route 1 add move
/crit map route 1 add break
/crit map route 1 add click
/crit map route 1 add item
/crit map route 1 list
/crit map route 1 remove 2
/crit map route 1 clear
```

- **move**: look at a valid support block to record a teleport waypoint.
- **break**: look at the exact block to mine with Dungeon Breaker. Record each block separately. Protected blocks from the pinned Noamm BreakerHelper list are excluded.
- **click**: look at a chest, a recognized Wither Essence/Redstone Key head (including wall heads), or a lever. The collector sends a real block-interaction packet after checking reach and line of sight.
- **item**: look near a visible secret drop or a Noamm-known item-secret location. A visible drop records its name; a known spawn without a visible entity records a location for recognized dungeon secret drops.

Record intermediate moves around corners or obstacles. The runner can find a few nearby valid approach blocks automatically, but does not walk, phase through terrain, or invent unloaded geometry. Keep Dungeon Breaker in inventory or the hotbar; a missing tool requires an existing Noamm slot bind. For clicks it uses an empty hotbar slot, Dark Claymore, or Dungeon Breaker to avoid triggering a Wither Blade ability against a block.

Routes share the room target's layout identity and block-origin/rotation transform. They persist through Noamm's existing hidden target setting. The JSON schema upgrades to version 2 when saved; version 1 targets load without losing positions. Each target supports 64 steps. Removing a target removes its attached route; remaining target numbers shift down.

## Confirmation and already-collected items

A Dungeon Breaker step sends normal dig-start/dig-stop packets and waits for an incoming server block update. It does not remove blocks locally or accept Noamm's zero-ping removal as server confirmation. Non-instant blocks get a bounded mining duration based on the current tool's client destroy progress. An action timeout reports the specific step rather than resending indefinitely.

Chest interaction waits for the server chest response and closes only that owned chest menu. Head/lever interaction waits for a corresponding server block response. Noamm's SecretEvent is not used as proof: upstream posts some of those events on outgoing clicks or entity disappearance.

Item pickup uses incoming full-stack take-item packets, records the collector, and remembers confirmed pickup positions for the current dungeon. This lets a later route skip a drop already observed being collected by you or another teammate. A room whose entire secret count is confirmed can also skip its already-complete secret steps. An absent, removed or unloaded item alone is not proof of collection: without evidence the runner waits up to ten seconds, then reports the unconfirmed pickup. It cannot reconstruct pickup packets the server never sent to this client. Full inventory, missing spawn or server rejection may require user attention.

Every action uses the shared packet budget. An unsafe step, unexpected menu, manual input, death, world change or unconfirmed action stops with a versioned incident record. Low-health recovery pauses the current step; completed interactions/pickups are retained so recovery does not deliberately replay collected secrets.

## Health recovery

The former low-health stop threshold now starts retreat/healing for Clear to Blood, Auto Clear and map/secret travel. Outstanding teleports settle first; a bounded search chooses a direct, valid same-room landing farther from observed threats. If no safer reachable landing is known, it tries healing on the current safe ground. Wither Impact is aimed below the player and cast at most every 200 ms, subject to mana, client cooldown, safe predicted landing and the global packet budget. This is paced healing, not a packet burst.

It resumes at at least 65% health (or 15 percentage points above a higher trigger, capped at 95%). Tool selection and route timers are restored; death, unavailable required gear, manual cancellation or failure to recover within 20 seconds still stop with a reason. Blood Camp can recover during its initial/wave fighting and portal-wait travel, returning to the recorded fighting position afterward. Its tightly timed preparation retains its safety stop because interrupting a Ragnarock/ability sequence cannot be treated as a completed buff.

## Noamm inventory slot binds

When a required item is absent from the hotbar, the addon reads Noamm SlotBinding's existing `bindings` MapSetting. It searches main-inventory slots 9-35, opens the normal inventory, and uses the same SWAP input as Noamm's bound Shift-click to hotbar slots 36-44. It waits for an authoritative inventory update showing the expected item before closing its owned inventory and resuming. It does not edit binds, use storage/backpacks, choose arbitrary unbound slots, or move an occupied cursor stack. Missing items, missing binds or unconfirmed swaps are logged and reported. Required combat tools need compatible distinct hotbar destinations; a bound-swap cycle is bounded and stopped rather than repeating forever.

## Blood combat and Fels

After confirmed Ice Spray, Blood Camp equips Dark Claymore, lets the selection settle and LCM-attacks the initial group. Newly observed living initial mobs are added to the tracked group; disappearance/unloading does not count as a kill. Once all tracked initial deaths are confirmed and the room is quiet for 500 ms, it moves to the recorded portal-wait point and continues LCM attacks on new waves until Watcher completion.

Auto Clear classifies Fels using the same Enderman model test used by pinned Noamm StarMobESP, with a Fel-name fallback. Fels use Dark Claymore mage-beam combat and LCM positioning while keeping the existing armor/loadout. They do not become minibosses for automatic LCM-loadout selection. Normal defensive RCM casts are suppressed when a Fel is within their nearby threat area; emergency healing remains a separate survival action.

Build and executable policy tests cover persistence migration/order, server-evidence rules, bind-slot boundaries, health hysteresis/pacing, initial-wave gates and Fel classification. Live digging, secret collection, inventory confirmation and healing must still be checked in a dungeon. Do not interpret compilation as proof of server acceptance.

### Recovery and inventory diagnostics
Health recovery restores required travel/combat tools, but does not require a temporary Ice Spray or other crowd-control item to be restored before resuming combat. Normal and starred Ice Spray share the recovery group. An explicit local death message fails recovery even when a Revive Stone restores health immediately. Inventory recovery prefers a matching item with a valid existing Noamm binding; a failed lookup logs item IDs by slot for the current inventory snapshot. It never chooses an arbitrary unbound destination.

### Healing during LCM combat
When a loaded miniboss or Fel is within 18 blocks in the same room, recovery gives healing a bounded turn: at most one ground Wither Impact cast, then returns to Dark Claymore after 250 ms. If no cast can be made within one second of the healing phase, it yields to combat anyway. The normal Auto Clear Ice Spray and mage-beam logic resumes, and recovery cannot immediately preempt it again for four seconds in that room. This combat handoff does not assert that health recovered, a wand activated or a mob was frozen. Outside nearby LCM combat, normal health-target recovery remains.

Recovery retreat scoring includes player-model minibosses as well as native enemies. If direct Etherwarp retreat is unavailable and a threat is within eight blocks, it evaluates twelve directions and three pitch angles for a predicted Wither Impact escape. The destination must be loaded, in-room, supported, unobstructed, free of hazards/NPC overlap and increase the nearest threat distance by at least two blocks to at least six blocks. Movement waits for server position confirmation; timeout/divergence is logged and never blindly repeated. Ordinary nearby threats also receive a bounded healing turn, followed by 1.5 seconds for combat; nearby LCM threats retain the four-second window. Failure to find an escape remains possible and is not treated as proof that the current position is safe.
