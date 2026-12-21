package com.github.noamm9.untitled.autoclear;

public final class RoomLoadoutPolicy {
    public static boolean switchForRevealedMini(boolean autoLcm,boolean hasMini,boolean alreadyLcm,boolean pendingTeleport) {
        return autoLcm&&hasMini&&!alreadyLcm&&!pendingTeleport;
    }
    public static int slot(boolean combatRoom,boolean miniboss,boolean autoLcm,boolean autoRcm,int lcm,int rcm) {
        if(lcm<1||lcm>9||rcm<1||rcm>9)throw new IllegalArgumentException("Loadout slot outside 1-9");
        if(!combatRoom)return 0;
        return miniboss?(autoLcm?lcm:0):(autoRcm?rcm:0);
    }
}
