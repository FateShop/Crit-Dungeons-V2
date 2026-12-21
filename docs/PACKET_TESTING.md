# Controlled packet testing

Local experimental budgets use a rolling 100 ms window: 5 projected packets for ordinary actions and 8 for urgent recovery/defense. Both also share a rolling 50-packet-per-second ceiling; urgent actions cannot bypass it. There is no five-second ceiling. Writes, queued packets and active reservations are shared across controllers. Mandatory replies are observed but never filtered. Combat weapon switches and miniboss Ice Spray use urgent headroom. Etherwarp use reserves its immediate use packet plus any needed preparation refresh, rather than also reserving future protocol replies. Outstanding queue reservations retain their existing 250 ms expiry. These are local targets, not known Hypixel limits; actual mandatory/other-mod writes may exceed them.

Addon Wither Impact casts now share a conservative five-second shield timer. Casts during that timer do not extend it. A sent attempt is not server acceptance evidence. Recovery sends at most one healing cast per turn, then resumes normal tasks; if no cast is available, it yields after 1.5 seconds of healing preparation. It does not remain casting until 65% health. Manual and external-mod casts are not reliably covered by the local shield timer.

Mechanics reference: https://hypixelskyblock.minecraft.wiki/w/Shadow_Warp

## First test: travel only

1. Restart Minecraft. Run `/crit version` to verify the loaded build.
2. Open `/crit`, choose **Testing**, then **Prepare travel test**. It stops active automation and disables automatic Blood Rush and Blood Camp. Use **Restore my switches** afterward to restore the previous switches within this game session. Keep other settings/mods unchanged for a meaningful comparison.
3. Click **Open map** in the Testing page. In a dungeon, normal left-click the map to travel between already cleared rooms three times. Do not Ctrl-click or start clearing during this test.
4. Run `/crit etherwarp packets`. Tell Codex `travel test done`, whether a kick occurred, and whether movement stalled. Include the room/time for any problem. Logs are available locally; no upload is required.
5. If kicked, stop this test and report it instead of repeating kicks to probe the limit.

## Later tests

After reviewing travel logs, separately test an ordinary room using `/crit clear start`, a naturally occurring healing recovery, key pickup, and Blood Camp. Do not deliberately take lethal damage to trigger healing. `/crit clear stop` cancels active clearing/travel/Camp controllers. Only then compare several combined Blood Rush runs.

Compare packet counts/action sources over 100 ms, one second and five seconds, waiting time, confirmed retreats, healing attempts, deaths and kicks. Change one setting at a time. A successful run is evidence, not proof of a safe threshold. Versioned logs remain in `latest.log` and `config/crits-addons/automation-incidents.jsonl`. The 10-second timeline is diagnostic only; no 10-second limiter was restored.

Wither Impact attack, movement and room-search reservations count the immediate use packet after the separately synchronized weapon switch, instead of reserving four packets for future server/protocol effects. Defensive casts likewise reserve one immediate use. Mage beams retain a three-packet reservation and use urgent priority. The observer still counts all resulting writes; mandatory replies remain unfiltered. This corrects over-reservation under the five-packet ordinary burst target, not the configured target itself.

## Per-tick action groups and swap timing
Addon actions share a client-tick gate: one left-click group, one right-click group, one hotbar switch, one inventory action group and one command group per tick. A click group can include aim, swing/use and look restoration; it is not a one-raw-packet rule. Walking/look/protocol replies remain independent. Actual outgoing click and hotbar packets are observed too, so addon actions respect already observed input, but manual/mandatory traffic is not filtered. After a hotbar switch, an addon click becomes eligible on the next client tick. Existing ability cadence, packet headroom and outstanding movement confirmations still apply, so the next tick is eligibility rather than a guarantee under congestion. A click is not followed by another addon hotbar switch in the same tick.

Combat, wand and secret-tool paths no longer add wall-clock weapon-settlement waits on top of this tick gate. Gyro can send its prepared server-facing aim and swing in one logical action after the swap tick, without moving the local mouse/camera. Reservations transfer into real queued addon packets immediately and then into observed writes, avoiding a duplicate 250 ms charge. Protocol packets cannot consume these reservations. Cancellation/cleanup still restores temporary state.

### Etherwarp exception
Confirmed and speculative Etherwarp preparation/use are exempt from the per-tick action-group gate. Their queued packets remain included in the 50-per-second and 5-normal/8-urgent-per-100-ms budget, but Etherwarp use does not claim the ordinary right-click tick group. It can therefore execute without the added swap-to-click tick wait when its existing runner permits. Landing confirmation, terrain/pose checks and original runner timing remain. Door interaction, combat, wands and other item uses keep the tick-group rule.

Door opening uses the vanilla game-mode block-use path with a single packet reservation after the separate hotbar switch tick. Its hit position/face/vector already identify the selected door block, so the previous artificial look and look-restore packets are omitted. Loaded door type, reach, line of sight, key and open confirmation checks remain. It waits when actual packet allowance is unavailable rather than bypassing configured limits.
