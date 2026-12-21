# Master Mode indicators

Open `/na` > **Master Mode**. All three features are disabled by default and only run on their matching Master Mode floor after the exact boss dialogue. Enable them before entering the boss. Move and scale their individual HUDs using `/na hud`. Existing Untitled features stay in their category.

- **M3 Fire Freeze**: exact Professor dialogue `Oh? You found my Guardians' one weakness?` starts a 106-unit (5.3 second) countdown, then displays FIRE FREEZE NOW for two seconds. Countdown Ticks is configurable because established implementations differ: Skyblocker uses 114 ticks, Odin uses 60. This is a reminder and never uses the item.
- **M5 Livid Spawn**: Livid's Orb/Thorn dialogue starts a 260-unit countdown (13 seconds), matching SkyHanni MobFinder. LIVID READY means the predicted end of opening invulnerability, not first entity appearance. Countdown Ticks and Chat Alert are configurable.
- **M6 Terracotta Phase**: Sadan's opening dialogue arms phase 1. A flower-pot placement marks a dead terracotta pedestal; its later removal advances that pedestal's generation. The HUD shows the highest observed generation, capped at 5. Multiple terracottas in the same generation do not each increment the phase. ENOUGH clears it. It describes observed waves, not five evenly timed intervals. Enable before the opening dialogue; enabling midway intentionally shows no guessed wave.

World change, leaving the matching floor and disabling clear countdown state; M6 also resets outside its boss room. No tasks, item use, packets or upstream setting changes are created. Normal upstream settings/HUD persistence is used.

## Integration

The enum mixin retains UNTITLED and adds MASTERMODE; a pinned CategoryPanel.render redirect labels it Master Mode. Discovered feature objects live under features.impl.mastermode. The abstract countdown base lives under com.github.noamm9.lib, excluded by the upstream scanner, which otherwise attempts INSTANCE lookup even for abstract Feature subclasses.

Pinned LocationUtils, BlockChangeEvent and CategoryPanel.name invocation were checked against the exact 1.3.4 cheat JAR; source checked at tag c7171fffa8b3c813599d5baa7d1ca95c35d5760d.

Timing references (mechanics only; no upstream implementation copied):
- https://github.com/SkyblockerMod/Skyblocker/blob/master/src/main/java/de/hysky/skyblocker/skyblock/dungeon/FireFreezeStaffTimer.java
- https://github.com/odtheking/Odin/blob/main/src/main/kotlin/com/odtheking/odin/features/impl/boss/TickTimers.kt
- https://github.com/Noamm9/NoammAddons/blob/1.3.4/src/main/kotlin/com/github/noamm9/features/impl/dungeon/solvers/LividSolver.kt
- https://github.com/Noamm9/NoammAddons/blob/1.3.4/src/main/kotlin/com/github/noamm9/features/impl/dungeon/TerracottaTimer.kt

## Verification

Build with JDK 25 using gradlew.bat build; masterModeTest exercises wave grouping, duplicate updates, inactive events, cap and resets. Runtime verification remains required: category discovery/label, repeated toggles, HUD editing, restart persistence, M3 prompt alignment, M5 invulnerability end, and M6 pedestal transitions/wave grouping on live Hypixel. Missed updates, chunk loading or changed server mechanics can make the M6 count inaccurate. Server timing estimates are not proof of current Hypixel behavior.

## M3 trigger reliability fix

Inspected SkyHanni at 787d803c13d7a9c19c2bcddeaa86e8b528cc7019. Its FireFreezeFeatures tracks already active abilities through elder-guardian sounds, volume 0.2 and pitch-derived remaining time `(2 * pitch + 1)` seconds. It does not implement a Professor use-now reminder. Reference: https://github.com/SkyHanniStudios/SkyHanni/blob/787d803c13d7a9c19c2bcddeaa86e8b528cc7019/src/main/java/at/hannibal2/skyhanni/features/itemabilities/FireFreezeFeatures.kt

The reported run's latest.log contained the exact Professor trigger and the saved M3 feature was enabled. The reminder now receives cancelled chat, normalizes formatting/curly apostrophes/outer whitespace and does not require packet-derived inBoss state. Matching M3 dungeon context and exact boss dialogue remain required. Trigger acceptance logs countdown ticks and current inBoss state for live diagnosis. Saved feature toggles and HUD positions are retained; corrected timing uses a new setting key. BossCountdownTest checks wrong-floor rejection, unrelated-message rejection, normalized trigger acceptance, one prompt at the exact tick, duplicate prevention, expiry and resets. JDK 25 build and git diff --check passed; no live Hypixel rerun was performed.

Follow-up: SkyHanni MobFinder predicts Professor spawn 10.3 seconds after the guardian-weakness line and Livid spawn 13 seconds after the Orb/Thorn line. M3 now defaults to 5.3 seconds (106 units, subtracting the five-second Fire Freeze windup); M5 defaults to 13 seconds (260 units) from that later line. Both use monotonic elapsed-time deadlines, checked on client ticks, rather than counting server ping events. The setting key is skyhanni_countdown_ticks so previous defaults 114/340 do not override corrected defaults. Saved feature toggles and HUD positions remain intact. Regression checks cover both exact deadlines with a fake clock.

## Direct message callback follow-up

The subsequent run contained the Professor dialogue but no countdown-start diagnostic despite the feature being enabled. This does not isolate whether upstream chat dispatch or the floor gate prevented acceptance. Added a Fabric ALLOW_GAME observer in a discovered ISelfInit bridge, keeping the Noamm listener as a fallback. Countdown deduplication prevents two deliveries from restarting it. The bridge uses Fabric client ticks and resets on level change/disconnect; disabled features do no countdown processing. It logs trigger delivery with floor context, accepted countdowns and alert display. Alerts now show a title as well as the HUD and optional chat message. Build/checks passed; live Hypixel triggering remains unverified.

## Confirmed floor-gate failure

The next live run logged the exact M3 trigger through BOTH Noamm and Fabric, with inDungeon=true, floor=F3, number=3, master=false. The master-only gate therefore rejected it; the message callbacks were working. Countdown indicators now accept either F3/M3 and F5/M5 using inDungeon plus the matching floor number. M6 wave tracking remains master-only. Both countdown arming and rendering/ticking use the same corrected gate. Existing countdown regression tests cover acceptance with a matching floor and rejection without it. Live alert rendering after this fix still requires a new run.
