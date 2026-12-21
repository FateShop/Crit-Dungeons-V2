package com.github.noamm9.untitled.bloodcamp;

/** Spawn-head armor stands are not the live enemies; real player-model Watcher mobs are eligible. */
public final class BloodMobPolicy {
    public static boolean target(boolean alive,boolean armorStand,boolean localPlayer,boolean teammate,boolean watcher,
                                 boolean playerModel,boolean recognizedName,boolean hostile,boolean textureMatch) {
        return alive&&!armorStand&&!localPlayer&&!teammate&&!watcher&&(recognizedName||textureMatch||hostile&&!playerModel);
    }
}
