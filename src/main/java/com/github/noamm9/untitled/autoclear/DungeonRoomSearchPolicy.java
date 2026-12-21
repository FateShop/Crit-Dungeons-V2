package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;

/** No local empty scan can certify a dungeon room clear. */
public final class DungeonRoomSearchPolicy {
    public static final long EMPTY_GRACE_MS=250;
    public static final long ARRIVAL_SETTLE_MS=150;
    public static final long ABANDON_RETRY_MS=50;
    public enum Action { COMPLETE, COMBAT, WAIT, SEARCH, TIMEOUT }
    public static boolean confirmed(boolean calibrated,Collection<String> serverStates) {
        return calibrated&&serverStates.stream().anyMatch(s->s.equals("CLEARED")||s.equals("GREEN"));
    }
    public static Action decide(boolean confirmed,int mobs,long emptyMillis,long searchMillis,long timeoutMillis) {
        if(confirmed)return Action.COMPLETE;
        if(mobs>0)return Action.COMBAT;
        if(searchMillis>=timeoutMillis)return Action.TIMEOUT;
        return emptyMillis>=EMPTY_GRACE_MS?Action.SEARCH:Action.WAIT;
    }
    /** Prefer the next nearby uncovered vantage; vertical separation covers multi-level rooms. */
    public static Vec choose(Collection<Vec> candidates,List<Vec> visited,Vec source) {
        return candidates.stream().filter(p->visited.stream().noneMatch(v->
            Math.hypot(v.x()-p.x(),v.z()-p.z())<6&&Math.abs(v.y()-p.y())<4))
            .min(Comparator.comparingDouble(p->source.distance(p)+Math.abs(source.y()-p.y())*.5)).orElse(null);
    }
}
