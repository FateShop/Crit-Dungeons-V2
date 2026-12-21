# M3 Blood Camp streak target

The requested target is ten consecutive successful solo M3 Blood Camps on the tested build. The 45-second timer runs from observed dungeon start to the camp sequence starting in Blood. A pass also requires confirmed Watcher completion after the camp combat sequence, with no death, kick or automation failure. Starting quickly alone is not a pass. Boss-portal entry and its separate score gate are not needed to prove the Blood combat finished.

The counter resets on failure. Each process/build starts a fresh streak so restarts cannot hide failed or unfinished attempts. The current streak is exposed as `trial.streak` in the developer heartbeat; do not infer it from successful local tests.

The in-mod trial recorder writes `config/crits-addons/dev/m3-trials.jsonl` with unique attempt IDs, build IDs, dungeon-start/camp-start events, measured elapsed time, failure reasons and resulting streak. It is armed by an explicit `/crit dev test m3` / developer `queue-m3` request. A camp-start deadline miss is recorded at 45 seconds even if the supervised developer keeps running the failed attempt to collect diagnostic evidence.

`python scripts/run-m3-trial.py --stop-on-failure` requests one attempt, watches the heartbeat, prints phase changes and stops that supervised attempt on a recorded failure. It does not change packet limits, install builds, handle authentication or patch code. The developer diagnoses failures and stages tested updates separately.

While local developer control is armed, failed path searches can save bounded, immutable terrain fixtures under `config/crits-addons/dev/search-fixtures/`. Captures preserve the palette, collision/outline shapes, carpet/slime flags, unknown cells, NPC exclusions, start/goal, rules, room graph and scored hubs. They are throttled to one per ten seconds, capped at 64 files and four million cells per file, and written off the client thread. No chat messages or credentials are captured.

Replay a capture without Minecraft:

```powershell
.\gradlew.bat replayEtherwarpFixture -Pfixture=C:/path/to/search-123.json.gz --console=plain
```

This replays the actual bounded search and checks the legality of any returned edges. A fixture pass is not a live dungeon pass.

## Progress

The first recorded attempt on `1.0+c42a46cee02c` failed the 45-second deadline. Its first Slime room hit three unconfirmed Hyperion movements; room-level recovery added 1 + 2 + 4 seconds of retry backoff. A focused change keeps Auto Clear active after the existing movement-confirmation timeout, records the failed source/destination, and requires a fresh confirmed Etherwarp approach before resuming Hyperion movement. It does not retry the unconfirmed cast or shorten the confirmation timeout. Full build and regression checks passed; live validation continues. No successful streak has yet been established.

The next attempt (`1.0+0bf036237d37`) reached Balcony at 44.6 seconds and missed the camp-start deadline. Logs also identified optional non-starred ranged pursuits while healthy; those now require recent damage/health pressure beyond the normal five-block defense radius. Starred mobs remain eligible regardless of distance. Defensive RCM against a lone miniboss now requires a useful shield; ordinary surrounding enemies still permit defensive blasts, and Fel LCM rules remain.

The third attempt (`1.0+c56b6009ba81`) missed the deadline while travel stalled in Diagonal. Live failure captures were added and replayed offline. Capture bounds were corrected to retain the complete selected room corridor and full vertical extent, and scored-hub iteration order is preserved. The first captured L-shaped-room case reproduced failure with zero route steps. A ray-witness fallback after the existing quick/refined grids found a validated two-hop route in approximately 316 ms, while the existing long-wall detour regression continued to pass. New live-room regression data is stored in `src/test/resources/etherwarp/diagonal-blocked.json.gz`. The entire search still shares its original maximum 600 ms deadline; the additional discovery stage only uses remaining time and never expands into unrelated dungeon branches. Positive discovered witnesses retain deterministic ordering and are tried before untested grid candidates.

Attempt four (`1.0+92d762ba10db`) cleared Well and Spider but died at 38.8 seconds to Zombie Knight while approaching Spider's exit. Recovery cast an escape at 3.87/40 health and resumed at 6.92/40 after server-confirmed movement. Logs then showed wounded door Etherwarp requests waiting on the normal five-packet burst threshold. Addon actions below half health now retain the existing urgent eight-packet burst allowance after recovery yields; the 50-addon second and movement confirmation boundaries remain. The full build, live-room geometry regression, and new wounded-escape budget checks pass. Streak remains zero; further live tests are required.
