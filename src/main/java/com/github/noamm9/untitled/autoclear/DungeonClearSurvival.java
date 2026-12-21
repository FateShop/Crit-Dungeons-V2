package com.github.noamm9.untitled.autoclear;

/** Prioritize nearby pressure; never interrupt an ability that is awaiting server confirmation. */
public final class DungeonClearSurvival {
    public static boolean impactUseful(int ordinary,double health,boolean shieldReady,boolean felNearby) {
        return !felNearby&&(ordinary>0||shieldReady&&health<.85);
    }
    public static boolean emergencyAllowance(double health,boolean closeMini,boolean exposed) {
        return Double.isFinite(health)&&health>=0&&(closeMini||health<.4||exposed&&health<.85);
    }
    public static boolean defense(long now,long lastDefense,boolean pending,int nearby,double nearestMini,double health,double damage) {
        return !pending&&now-lastDefense>=750&&nearby>0&&(health<.7||damage>=.08||nearestMini<6||nearby>=2);
    }
}
