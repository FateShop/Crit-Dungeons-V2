# Map room-selection blocker: targeted diagnostic retest

**Historical procedure, superseded 2026-11-15:** User has passed the M/FIFO,
old-policy Escape-stop and fresh-run checks below. Latest approved behavior makes
Escape close-only in any GUI and emergency only for active routing with no GUI;
its separate pending guide is [phase2-gui-escape-retest.md](phase2-gui-escape-retest.md).
The earlier popup-only candidate is not matching evidence. Earlier source
diagnosis and old-policy instructions below describe the prior candidates.

User clarified that Escape occurred between the successful click and first
STOPPED_RUN. That intentionally stops the current run; M does not rearm it.
For the next acceptance test enter a fresh dungeon, use **only M** between
room clicks, and test Escape last. The foreign-window input fix described below
is independently valid; it is not claimed to explain that confirmed Escape.

Status: **FAILED live verification; STOPPED_RUN source pending.** The 2026-11-15
candidate fixes a demonstrated missing native-window admission check: Crit's
keyboard HEAD hook previously stopped on a foreign-window Escape that vanilla
26.2 discards. The user's actual stop has not yet been attributed to such an
event. New Escape-only stop-source and matching-popup transition logs preserve
that distinction. It does not claim to restore clicking in-game, complete
Phase 2, or pass loadout observation. All
movement/application safety gates stay closed. Do not replace v0.1.0.

## Candidate and isolated setup

Use only the existing copied Prism instance **26.2-loadout-observation** with
Minecraft 26.2, JDK25 and the exact Noamm 1.3.5 cheat dependency. Exit that client
before replacing its test addon. Keep exactly one enabled addon with ID
`untitled`; preserve the previous observation JAR as a disabled backup. The
original **26.2** instance and published v0.1.0 are unchanged.

Candidate bundle: `build/map-selection/<12-character-source-commit>/`.
Read its `manifest.json` for the exact artifact/version/source/SHA256. The JAR
name starts `Crit Addons-0.1.1-dev.map-selection+g` and ends `-26.2-cheat.jar`.
The bundle also contains source.zip and this guide as MANUAL-TEST.md. Reproduce
with `scripts/Build-LoadoutObservation.ps1 -Purpose map-selection` from committed
source. The script builds/tests/packages only and does not install or launch.

Noamm dependency SHA256:
`6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
Check the candidate hash against its manifest rather than the old observation
manifest. Keep Dungeon Map Popup and Travel Loadouts enabled under Crit Addons,
and Noamm Dungeon Map / Map Enabled / Cheater Map enabled.

## First discriminating test

1. Launch the copied profile. Enter a fresh F7 dungeon on alpha.hypixel.net,
   before boss entry/run end. Wait for Noamm's actual room map.
2. Start a **fresh dungeon**, since a correctly stopped previous run must not
   be rearmed by M. Open the popup with **M** (or your configured popup binding). Release the
   key and let the map draw. With no Ctrl/Shift held, left-click the interior
   of one visible known room once.
3. Record what happens: **Queued travel**, active destination, or the exact
   **Selection blocked** reason. A rejection should stay visibly readable in
   the popup. No actual movement or loadout switch should occur while gates
   are missing. Keep this first failure's evidence before doing more clicks.
4. Close with **M**, reopen with **M**, release it, then click another visible
   room once. Record whether a new request is accepted behind the first; no
   active request should be replaced. Repeat once more if useful.
5. Keep Esc for the final control test. If STOPPED_RUN returns after M, preserve
   the new `Crit run stop`, `Crit escape input` and `Crit map toggle` records.
   If the click is silent, the native-vs-screen trace below is the key evidence.
   If a reason is shown, send its exact text/code. Do not bypass the rejected
   check or treat a diagnostic reason as proof of its underlying cause.

## Collect only the relevant trace

Find the actual copied instance's Minecraft directory using Prism **Folder**.
Read that copy's `logs/latest.log`. Capture only lines containing
`Crit map input`, `Crit map click`, `Crit map toggle`, `Crit escape input`, or
`Crit run stop`; do not send the full log or unrelated chat.
For example, use the real absolute directory:

```powershell
$testMinecraft = 'C:\absolute\copied-instance\minecraft'
Select-String -LiteralPath (Join-Path $testMinecraft 'logs\latest.log') -Pattern 'Crit map input','Crit map click','Crit map toggle','Crit escape input','Crit run stop' |
    Select-Object -Last 80 -ExpandProperty Line
```

Return those lines with the exact on-screen outcome, candidate source/hash,
GUI Scale/window size, whether the popup was newly opened/reopened, and whether
you used M or Esc earlier in that run. The bounded native trace uses a serial
number to correlate receipt at the raw callback with the screen decision:

- Native line with no corresponding screen line: investigate event interception
  before Screen.mouseClicked; it is not proof of a map target or server failure.
- Screen line with a rejection code: investigate that precise failed boundary
  and its recorded run/generation/view/frame data.
- Accepted request: verify active/pending FIFO and repeat close/reopen before
  considering the room-selection blocker resolved.
- `Crit map toggle` before/after records show whether the actual M-close/open
  changes stopped state. GUI/manual pauses alone do not set STOPPED_RUN.
- `Crit escape input windowMatch=false accepted=false` is an ignored callback
  that cannot mutate held keys or stop state after this fix.
- `Crit run stop source=RAW_ESCAPE` paired with `windowMatch=true` attributes
  a stop to an accepted Minecraft-window Escape. The bounded class/method
  origin helps distinguish native versus programmatic call paths; it does not
  alone prove who generated a key. Never suppress this real emergency path.
- `Crit run stop source=FATAL` attributes a fatal API stop. Lifecycle termination
  clears the epoch/work and is distinct from a same-epoch stopped latch.

Native logging is limited to the first 64 popup left presses per process;
screen logging is bounded too. Popup logs cover at most32 transitions, Escape
logs at most64 presses, and stop logs at most64 actual transitions per process.
Only Escape and the actual matching popup binding are key-diagnosed; no typed
text, chat, key sequences, window handles or stack arguments are recorded.
Keep the first few cases or restart the copied
profile for fresh bounded evidence. No chat, inventories or credentials belong
in this report; the log contains only selection/input diagnostics.

## After ordinary selection works

Retest resize/GUI Scale with a freshly rendered map and a separate fresh run.
Check that Ctrl-left/Shift-right/right clicks do not queue fallback travel and
that clicks outside rooms do not invent targets. Use **Esc only last**: it must
clear tasks and prevent passive same-run rearming; fresh-run state must not
inherit the old request. Boss entry/exit/disconnect retain termination behavior.

Report actual room-selection results. Loadout observation remains blocked until
the regression is actually resolved; its separate cases in
`phase2-loadout-test-instructions.md` have not passed merely because this
diagnostic candidate built. Movement completeness remains a separate blocker.
