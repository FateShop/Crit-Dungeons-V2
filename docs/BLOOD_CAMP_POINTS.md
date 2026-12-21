# Blood Camp combat points

Blood Camp no longer uses Gyro or Ice Spray. Auto Clear outside Blood Camp is unchanged.

## Recording

Inside the identified Blood room, stand centered on the supported block at each desired stop and run:

```text
/crit camp record combat-1
/crit camp record combat-2
/crit camp record combat-3
```

Record at least two different blocks, including combat-1. Up to combat-16 is supported; extra numbers may be skipped. Re-record a name to replace its block. Delete one using `/crit camp remove combat-3`. Use `/crit camp inspect`, `/crit camp preview`, and `/crit camp validate` to review the profile.

The existing pillar, portal-wait, portal-entry and LCM equipment proof remain required. Existing profiles retain these recordings and old gap/Gyro/Ice records; obsolete records are ignored, and no positions are invented. Combat points save in the same Noamm profile setting as exact room-relative feet/support coordinates and rotate across matching dungeon layouts. Old wand/gap records need not be re-recorded. Different room layouts and changed/obstructed supports still fail validation.

## Sequence

1. Confirm pillar arrival and equip/confirm LCM.
2. Deploy flux immediately; at six seconds remaining, channel Ragnarock as before.
3. Travel to combat-1 and wait for server-confirmed arrival.
4. Aim/click with the existing Noamm native mage-beam sequence. Count two dispatched Claymore swing packets, not merely scheduled input callbacks. Failed/canceled input is not counted as a shot.
5. Choose another recorded point maximizing its distance to the nearest live Blood mob. Prefer points with a visible target within the existing 15-block beam range; ties use the lower point number. Never select the current point as the next stop. If nothing is hittable from the current stop, reposition without firing at empty space.
6. Repeat two-beam bursts and movement while live Blood mobs remain. After a previously observed group is absent for 500 ms, return to portal-wait. This is group emptiness, not proof that the entire Watcher encounter is complete.
7. Sit at portal-wait until another live group appears, then repeat starting at combat-1. Only positive Watcher completion plus the existing score/portal checks permit portal entry.

Flying armor-stand spawn heads are not attack targets. Noamm's standalone Blood Mobs Triggerbot must remain off to avoid duplicate click ownership. The old timed-head attack loop and wand retry scheduler are removed from Blood Camp. Native snap-to-target, one-server-tick click scheduling, packet budgets, exact armor proof, confirmed Etherwarp, inventory retrieval and health recovery remain in place. Knockback/health recovery invalidates the current landing burst so shots are not inherited at an unconfirmed position.

## Verification

The build runs deterministic rotation tests (first point, arrival gating, exactly two dispatched shots, nearest-mob scoring, exclusion of current stop, empty group, cleanup/recovery and wave restart), profile roundtrip/bounds checks for numbered points, and existing controller/packet/geometry regressions. This does not establish live server acceptance, guaranteed kills, or route availability between user-selected points. No live dungeon test is run automatically.

## Native click dispatch correction

The first recorded run with combat points repeatedly reached the beam-aim stage but did not queue native clicks: the delayed callback requested three packets in a normal five-packet window already carrying protocol traffic. Each denial canceled the pending click and restarted aiming, leaving fresh reservation overhead on every attempt.

The pending attack now survives budget denial and rechecks on the next server tick. It does not reserve another aim unless the target becomes stale, leaves view, dies or ownership changes. A native air beam requests one swing packet; native entity/block input reserves two packets and uses the existing urgent eight-packet burst allowance. The 50-addon/second and 5 normal / 8 urgent per 100ms limits are unchanged. Deferred native aim/click packets are explicitly attributed before channel queueing so their actual writes consume the reservation instead of leaving a phantom reservation. Protocol packets and another controller's owned packets cannot be relabeled. This is accounting only: no packets are rewritten or canceled, and clicks still use Noamm's native helper.

Regression checks reproduce the blocked three-packet request under four protocol writes, demonstrate progress for one real swing without increasing the cap, verify reservation transfer, and verify native packet ownership/expiry. The first live rerun is still needed to confirm observed firing and server acceptance.

## Bound inventory confirmation

The November 11 log shows LCM equipping and flux deploying successfully; the subsequent Ragnarock inventory-to-hotbar recovery timed out. The old confirmation accepted only a destination slot update and checked the local predicted destination. The replacement consumes authoritative packet contents for either side of a SWAP: inventory-menu source/hotbar slots, direct player-inventory slots, and full inventory-menu contents. A source update must contain the item displaced from the hotbar, and a destination update must contain the requested item. Any contradictory observed side blocks success. Both live inventory positions must match the expected exchanged identities for 100 ms before the inventory closes and Camp continues. Local prediction alone never confirms a swap.

Inventory identity includes base item, SkyBlock ID, UUID and count, distinguishing empty/non-SkyBlock slots. The confirmation deadline now starts at the actual SWAP send; menu/admission has its own bounded window. Logs include relevant received slot evidence and both live identities on failure, so another missing-packet case can be diagnosed without guessing. Tests cover source-only/destination-only updates, direct/menu slot indexes, empty displaced items, contradictory/out-of-order updates and rejected/prediction-only swaps. No live-server result is implied.
