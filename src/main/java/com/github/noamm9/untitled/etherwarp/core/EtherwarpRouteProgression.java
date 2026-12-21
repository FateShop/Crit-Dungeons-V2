package com.github.noamm9.untitled.etherwarp.core;

import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Arrival guidance, not a claim that the client can authenticate how a movement occurred. */
public final class EtherwarpRouteProgression {
    public enum Movement { WAITING, ARRIVED, DEVIATED }
    public static Movement classify(Vec previous,Vec current,Vec expected) {
        if(previous==null) return Movement.WAITING;
        double horizontal=Math.hypot(current.x()-expected.x(),current.z()-expected.z());
        boolean atTarget=horizontal<=.4&&Math.abs(current.y()-expected.y())<=.25;
        // Also supports short teleports. Walking to the same waypoint may count as arrival.
        if(atTarget&&previous.distance(expected)>.5) return Movement.ARRIVED;
        return current.distance(previous)>2?Movement.DEVIATED:Movement.WAITING;
    }
}
