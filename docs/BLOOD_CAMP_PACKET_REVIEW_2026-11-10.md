# Current Blood Camp behavior

The latest change replaces the Gyro/Ice and timed-head attack sequence with numbered combat stops. See [the combat-point guide](BLOOD_CAMP_POINTS.md) for current commands, movement/attack rules and verification limits. The records below are historical investigations, not the active sequence.

# Last-run packet and entrance review

Runtime inspected: `1.0+c09b504f1fef`, local log November 10, 2026.

## Blood Camp

Portal-wait landing was server-confirmed at 21:42:16; `PORTAL_WAIT -> WAVES` followed. The server's excessive-packet kick arrived at 21:42:21, about five seconds later. This is consistent with delayed enforcement, not proof of a specific server accounting window or threshold.

The bounded pre-kick write trace contains 512 writes covering 9.18 seconds. Rolling peaks within that captured interval were 14/100 ms, 74/second and 316/five seconds. In the final five seconds there were 255 writes: 214 protocol, 33 native movement, and eight attributed addon writes. Those figures count channel writes, not server acceptance. Earlier beam aiming generated repeated camera-look replacements between attacks. The final-second rate alone does not explain the kick.

The beam aim lease now suppresses redundant native look-only packets while the same server aim is held. Position-bearing packets and changed ground/collision flags remain eligible and are rewritten to the held aim. Explicit new beam aims, swings, acknowledgements, and protocol are preserved. Cleanup removes suppression on weapon/world/teleport changes. Packet ceilings are unchanged. Local policy tests cover 20 repeated looks, position preservation, flag transitions, and cleanup; a successful live run is still required before claiming the kick is fixed.

## Entrance

At 21:40:18 through 21:40:49, seven upstream rejections reported a camera-selected hopper at (-113,75,-171), while the packet target was (-120,68,-174). Mana/passenger checks passed. The pinned runtime bytecode confirms `TeleportUtils.canTeleport(yaw,pitch)` reads `Minecraft.hitResult` for the interactable check, despite accepting a separate rotation for its NPC check.

`PacketTeleportGuard` synchronously supplies the packet-aim block selection for that upstream check and restores the original camera selection in `finally`. It does not rotate the camera or send a packet. All other upstream checks still execute. Both Etherwarp and packet-directed Wither Impact use this adapter. Main-thread execution is enforced. This addresses the repeated hopper rejection; it does not assert all earlier bounded-search candidate failures are solved.

## Follow-up: use Noamm spawn trigger behavior

The next build replaces Crits Blood Camp wave entity scanning with a read-only adapter to the pinned upstream `bloodMobs` tracker, `getTicksLeft`, and `getEndBox`. Spawn identification, motion endpoint, initial/later spawn timing and box construction are thus upstream calculations, not a second approximation. Click readiness uses upstream Ping Compensation when configured, otherwise the same one-server-tick lead. Crits automatically chooses a ready visible box; upstream's standalone triggerbot instead requires the user to look at its box first.

Both wave attacks and the separate initial live-group attacks now call upstream `PlayerUtils.rotateTo`, schedule one server tick, then call upstream `PlayerUtils.leftClick`. They no longer call the custom beam lease/swing sender. Initial live-group selection remains the prior live-entity selection; wave selection exclusively uses upstream timed boxes. No mobs visible is not a wave trigger. Each tracked spawn gets at most one click, with canceled/budget-blocked attempts not marked sent. Delayed clicks recheck run generation, world, phase, life, menu, recovery, weapon, aim ownership and target validity. Cleanup invalidates pending actions; phase transitions retain sent-spawn deduplication.

Enable upstream Blood Camp + Blood Camp Helper so its tracker receives packets; leave its Blood Mobs Triggerbot off to prevent two click owners. Crits does not change upstream settings or its `tbClicked` values. Missing/incompatible tracking fails closed. Reflection members and the rotate/schedule/native-input contract were checked against the exact 1.3.4 cheat JAR using javap. Source reference: https://github.com/Noamm9/NoammAddons/blob/1.3.4/src/main/kotlin/com/github/noamm9/features/impl/dungeon/BloodCamp.kt

This change is not proof that Hypixel will accept automation. No live dungeon test is performed as part of this update.

## Explicit wand cooldown sequence

Gyro and Ice no longer advance on a local timer, mana actionbar, or a client cooldown flag. Their native clicks retry no faster than every 200 ms under the existing action/packet gates. Gyro uses left click; Ice uses right click. The held item and a response within 750 ms of a queued click must match the current wand phase. The response recognizes `This ability is on cooldown for 30s.` for Gyro and `...5s.` for Ice, allowing the preceding whole second/fraction while the newly-started cooldown counts down; other ability durations are ignored. A cooldown response indicates cooldown state, not guaranteed activation or that every mob was hit.

After Gyro's matching response the sequence waits at least 200 ms before Ice. After Ice's response it switches to the existing LCM initial-group combat, then timed wave combat. No response within ten seconds ends wand preparation without claiming success or sending LCM attacks. Native aiming replaces the prior wand movement-packet replacement listener. Stop/world/phase cleanup clears retry evidence. This update is locally tested, not live-server verified.

### Requested shorter retry cadence

Wand retry checks now run on a 5 ms daemon timer, coalescing to at most one pending client-thread callback. Minecraft state and input are touched only on the client thread. The wand-only click path bypasses the ordinary once-per-client-tick click admission group; the shared 50-addon-packets/second and 5 normal / 8 urgent total-packets/100ms limits remain. Consequently 5 ms is the requested retry-check cadence, not a guaranteed network-send interval. Native input processing and budget admission may be slower.

A fresh Gyro response immediately advances to the 50 ms delay. A fresh Ice response immediately attempts to select Claymore under the existing hotbar budget and starts the native LCM sequence when selected. It does not wait for the next controller tick to request the switch. Missing budget can still delay the switch, and the Noamm snap/native-click server-tick separation remains. Stop, disable, phase transition, world change and failed retry cancel the timer and invalidate queued callbacks. No live-server acceptance is claimed.

## LCM equip admission starvation (23:11 run)

Build `1.0+a61205e11ada` entered Camp LOADOUT at 23:11:32. At 23:11:33–36, the budget repeatedly reported four or five ordinary/protocol writes per 100 ms while the transaction requested two packets for equip-click and menu-close together. No equip click was sent before the four-second command-based deadline; the stop reason incorrectly presented this as an unconfirmed switch.

Camp and the shared room loadout transaction now admit the equip click alone (one packet), then admit menu closure separately. The existing five-packet normal burst ceiling is unchanged. The opening/admission window is ten seconds; the armor-confirmation window is four seconds from the actual equip click or already-selected server menu observation, bounded to fifteen seconds overall. Existing exact Camp armor proof, server menu selection, acknowledgement checks, refreshed-menu closing, and single-click ownership remain. Logs distinguish an unsent equip from one awaiting confirmation. Regression tests reproduce the four-protocol-packet baseline and verify split progress without exceeding the burst cap, plus separate timeout boundaries. No live dungeon test was performed.

## Early flux and six-second Ragnarock trigger

Preparation order is now confirmed pillar arrival → confirmed LCM loadout → immediate flux deployment/confirmation → wait for the Noamm timer to cross 120 server ticks (6 seconds) → Ragnarock channel → existing gap/Gyro/Ice/LCM sequence. Plasmaflux remains the preferred orb, followed by Overflux/Mana Flux when that is the available configured equipment. Other wand/weapon retrieval is prefetched during the post-flux timer wait, with the existing per-phase fallback, so it does not block early orb deployment. Existing flux confirmation, Ragnarock channel acknowledgement, packet caps and wand timings are unchanged. Sequencing tests cover early flux, blocked timer bypass, the 120-tick boundary and crossing, one-shot triggering, and stale acknowledgements.
