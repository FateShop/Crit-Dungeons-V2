# Dungeon Start Automation

The fixed two-forward-teleport opening sequence was removed at the user's request on November 8, 2026. Starting gear preparation no longer depends on facing direction, a forward landing, Wither Impact prediction, mana or a movement acknowledgement.

At Noamm's actual RunStartedEvent the enabled module equips the configured RCM `/loadout` slot using the shared confirmed menu transaction. After confirmation it starts normal Clear to Blood pathfinding if **Auto Clear to Blood** is enabled. That toggle remains off by default and retains the user's saved value. Mort is handled by normal pathfinding rather than a fixed opening cast.

Settings: `/crit` → Modules → **Dungeon Start Automation**. The previous feature JSON name `crits_dungeon_start_opener`, startup toggle/cancel setting identifiers and `/crit opener` status/cancel commands are retained for saved-config compatibility. LCM/RCM numbers remain in Auto Clear → LCM / RCM slots. The feature is enabled by default from the original explicit automatic-start request. Enabling it halfway through a dungeon does not replay the sequence.

There is one start per world/run. A confirmed RCM response is required before the optional Clear to Blood handoff. Duplicate events, failure, cancellation, disable, world/death and competing-controller ownership do not trigger a handoff. The shared service closes only its requested menu, recognizes exact requested-slot server equip/already-equipped text, and also accepts fresh armor inventory. It uses the existing packet budget and a bounded timeout. No local camera, position or held input is changed by startup.

The 05:48:44 incident showed a successful RCM switch followed by the obsolete forward-landing rejection. Removal of forward movement eliminates that dependency; this is not proof that every later dungeon route will be accepted.

Verified: full JDK 25 build, existing suites and loadout-only one-shot/cancel/reset/acknowledgement checks passed. The development menu/HUD/map smoke test passed and exited normally. Live dungeon-start loadout and automatic Clear to Blood handoff still need testing.