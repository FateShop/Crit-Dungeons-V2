package com.github.noamm9.untitled.autoclear;

public final class HealthRecoveryPolicy {
    public static boolean needed(float health,float maximum,double threshold) {return maximum>0&&health>0&&health/maximum*100<threshold;}
    public static boolean recovered(float health,float maximum,double threshold) {return maximum>0&&health/maximum*100>=Math.min(95,Math.max(65,threshold+15));}
    /** Active LCM threats cannot be left attacking while healing waits for an unreachable health target. */
    public static boolean yieldToLcm(boolean threat,int casts,long sinceCast,long healingElapsed,boolean healAvailable) {
        return threat && ((casts>0&&sinceCast>=250)||!healAvailable&&healingElapsed>=1000);
    }
    public static boolean combatWindow(long now,long until) { return now<until; }
    public static boolean retreatUseful(double before,double after,double moved) {
        return Double.isFinite(before)&&Double.isFinite(after)&&Double.isFinite(moved)&&before>=0&&moved>=3&&after>=Math.max(6,before+2);
    }
    public static boolean turnFinished(int casts,long elapsedSinceCast,long turnElapsed) {
        return casts>0&&elapsedSinceCast>=500;
    }
    public static boolean mayCast(long now,long lastCast,boolean cooldown,boolean mana,boolean safeGround) {
        return now-lastCast>=5000&&!cooldown&&mana&&safeGround;
    }
}
