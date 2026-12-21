package com.github.noamm9.untitled.bloodcamp;

/** Rotation has a separate admission; native mouse input emits a swing and optionally a hit action. */
public final class NativeBeamPolicy {
    public static int clickCost(boolean hasHitAction){return hasHitAction?2:1;}
    public static boolean waitForBudget(boolean valid,boolean admitted){return valid&&!admitted;}
}
