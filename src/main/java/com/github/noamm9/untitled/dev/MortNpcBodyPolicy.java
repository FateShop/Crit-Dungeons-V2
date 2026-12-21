package com.github.noamm9.untitled.dev;

/** Hypixel NPC UUID convention also used by pinned Noamm StarMobESP. */
public final class MortNpcBodyPolicy {
    public static double score(int uuidVersion,double horizontal,double yOffset) {
        if(uuidVersion!=2||!Double.isFinite(horizontal)||!Double.isFinite(yOffset)||horizontal>.75||horizontal<0||yOffset< -3||yOffset>.5)
            return Double.POSITIVE_INFINITY;
        return horizontal*8+Math.min(Math.abs(yOffset),Math.abs(yOffset+2.2));
    }
}
