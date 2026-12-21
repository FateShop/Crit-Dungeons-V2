# Saved room target blocks

Look at a solid support block inside the room you want to customize, with an Etherwarp item in your hotbar, then run:

- `/crit map target add`: append the looked-at block to the current room layout's targets.
- `/crit map target list`: show target numbers and their coordinates in this dungeon.
- `/crit map target remove <number>`: remove one target; following numbers shift down.
- `/crit map target clear`: delete this room layout's targets only.

You can also look at the desired block, press M and click **Save looked-at block**. This records for the room you are currently standing in, rather than a remote selected room.

Press M and Shift + left click a mapped room to visit every saved target in its recorded order. Left click still performs ordinary room travel; Ctrl + left click travels and clears. A room with no targets produces a message and starts no movement.

Targets use Noamm's verified clay origin, rotation and layout identity (name, shape, core hashes), so they can be reused at other dungeon coordinates/orientations. Recording/travel waits for identified origin/rotation and rejects mismatched layouts. Unloaded/unknown terrain is not fabricated. Targets persist in the Interactive Dungeon Map feature's hidden `crits_map_targets_v1` setting in the existing Noamm configuration. Changing worlds does not erase them.

The exact recorded support block must remain valid and, when loaded, retain its block ID. Carpets, slime, Mort's occupied support and other invalid landing geometry are rejected. Each target is planned through the existing bounded corridor search, checked live before use and reached through server-confirmed hops. The next target is not started merely because the player entered the correct room. Unsafe or unreachable targets stop the sequence rather than silently substituting a different target. `/crit map stop`, reopening the map, manual input and world changes cancel travel. Up to 32 targets can be saved per layout.

Versioned incident records include target index/count and the current goal. Build, persistence/rotation checks and map input smoke tests are verified separately from in-dungeon target travel.

Secret routes can now be attached to each target. See [SECRET_ROUTES.md](SECRET_ROUTES.md) for recording commands, pickup confirmation, health recovery and bound inventory tools.
