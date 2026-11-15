# Popup Escape close-only acceptance test

**Superseded; not a match for the current request.** This guide/build208fe65843a5
protects only Dungeon Map Popup and still stops in other GUIs or idle gameplay.
It has not passed the later any-GUI/active-route policy. Use the separate
[any-GUI acceptance guide](phase2-gui-escape-retest.md) and its distinct gui-escape
candidate. Old evidence below is historical and remains separate.

Status: **NEW BEHAVIOR PENDING IN-GAME ACCEPTANCE** (user amendment 2026-11-15).
Earlier user retest already passed M-close/reopen destination/FIFO preservation,
old-policy Escape STOPPED_RUN and fresh-dungeon queueing. That is separate from
accepting this new popup-only exception and does not certify a particular JAR.

## Install only in the copied test profile

1. Exit **26.2-loadout-observation** before replacing its test addon. Keep the
   original **26.2** instance and immutable v0.1.0 unchanged.
2. In `build/popup-escape/<source-commit>/`, read manifest.json. Keep the JAR,
   source.zip and MANUAL-TEST.md together. Check JAR SHA256 against the manifest.
3. Disable the previous Crit Addons test JAR in the copy and add the candidate
   `Crit Addons-0.1.1-dev.popup-escape+g<12hash>-26.2-cheat.jar`. Exactly one
   enabled addon with ID `untitled` should remain; do not add a control fixture.
4. Retain Minecraft26.2, JDK25, intended Noamm1.3.5 cheat, Dungeon Map Popup and
   Travel Loadouts settings, and Noamm Dungeon Map / Map Enabled / Cheater Map.
   Required Noamm SHA256:
   `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
5. Launch the copy with your authenticated account on the intended test server.
   Start a fresh dungeon; opening/closing the popup never rearms an old stop.

## Cases

No movement, automatic loadout selection or combat should occur while the
existing Phase2 capability gates are missing. Record destination/queue count,
visible messages and whether a pause menu appeared. Use actual known room tiles.

| Case | Actions | Expected result |
| --- | --- | --- |
| Popup closes only | Queue two rooms with plain left-clicks. Record active destination and pending order/count. Press and release Escape once while the actual popup is open. | Popup closes normally to gameplay. No STOPPED_RUN, task clearing, fatal toast or unexpected pause menu. |
| Retained FIFO | Reopen with M, inspect destination/queue, queue another room. | Same original active destination and pending work retained; new room joins the end. No automatic execution is admitted by closing the view. |
| Held closing key | With the popup open and work queued, hold Escape for about a second across closure, then release. Reopen with M. | Held repeats do not become an emergency stop after closure. Destination/FIFO retained; ordinary held-input pause ends after release under the existing rules. |
| Fresh outside Escape | Close the popup with M, release controls, then press a new Escape in gameplay. | Existing emergency behavior: clear active and queued work, retain enabled settings, latch STOPPED_RUN for that run. |
| Already stopped | After the outside emergency, open the map with M, close with Escape, reopen and try queueing. | Popup closes, but the preexisting stop stays latched; it must not rearm or revive old work. |
| Other GUI | In a fresh run, queue work, close with M, open inventory with E, then press Escape. | Inventory Escape still stops/clears work; the exception applies only to Dungeon Map Popup, not every GUI. |
| Fresh run / lifecycle | Leave/disconnect/end the test run normally and enter a fresh dungeon. Queue again. | No old tasks carry over. New valid run can queue. Existing death/revalidation/fatal/boss gates are not changed by this candidate. |

If something fails, preserve the first failure before more trials. A popup
close while already stopped is not a successful rearm; a menu-close event is
not loadout application. Report which cases passed/failed and the exact candidate
version/hash. This task does not pass loadout observation or advance Phase2.

## Bounded diagnostics

Use Prism **Folder** to find the actual copy's Minecraft directory. Share only
these relevant lines, rather than the full log or unrelated chat:

```powershell
$testMinecraft = 'C:\absolute\copied-instance\minecraft'
Select-String -LiteralPath (Join-Path $testMinecraft 'logs\latest.log') -Pattern 'Crit escape input','Crit run stop','Crit map toggle','Crit map click' |
    Select-Object -Last 80 -ExpandProperty Line
```

A fresh popup Escape should show `mapPopupOpen=true`, `popupClosePress=true`,
`emergencyPress=false`, with unchanged stopped state. A fresh Escape outside
shows `mapPopupOpen=false`, `emergencyPress=true` and a RAW_ESCAPE stop transition
if the run was not already stopped. Foreign-window callbacks stay rejected.
Logs are bounded and omit text/chat, inventory and stack arguments. Native screen
dismissal and actual visual behavior still need these manual checks.

Reproduce the candidate with:
`scripts/Build-LoadoutObservation.ps1 -Purpose popup-escape`.
The script packages committed source and runs checks; it never installs/launches.
Restore the disabled prior test JAR after exiting the copied client if needed.
