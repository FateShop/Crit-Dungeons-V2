package com.github.noamm9.untitled.etherwarp.core;

import static com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;

/** Unsent preparation only. The caller must still validate the actual-eye ray before every use. */
public final class EtherwarpPreparationMotion {
    private static final double EPS=1e-6;
    public static String rejection(Vec preparedEye,Vec actualEye) {
        double horizontal=Math.hypot(actualEye.x()-preparedEye.x(),actualEye.z()-preparedEye.z());
        double vertical=actualEye.y()-preparedEye.y();
        if(!Double.isFinite(horizontal)||!Double.isFinite(vertical))return "Unknown player position during packet preparation";
        // Server landings use +0.05 Y. Half/partial blocks can settle down to the floor below the predicted grid surface.
        if(horizontal>.05+EPS||vertical>.05+EPS||vertical< -1.05-EPS)
            return "Player moved beyond landing settlement during packet preparation (horizontal="+horizontal+", vertical="+vertical+"); recalculate";
        return null;
    }
}
