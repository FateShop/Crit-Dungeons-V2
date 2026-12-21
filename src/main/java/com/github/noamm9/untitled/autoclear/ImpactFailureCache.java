package com.github.noamm9.untitled.autoclear;

import java.util.ArrayList;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;

/** Bounded negative evidence; a timeout is never permission to replay the same movement. */
public final class ImpactFailureCache {
    private record Failure(Vec source,Vec destination,long until) {}
    private final ArrayList<Failure> failures=new ArrayList<>();
    public synchronized void reject(Vec source,Vec destination,long now) {
        failures.removeIf(f->now>=f.until);
        if(failures.size()>=64)failures.removeFirst();
        failures.add(new Failure(source,destination,now+30000));
    }
    public synchronized boolean blocked(Vec source,Vec destination,long now) {
        failures.removeIf(f->now>=f.until);
        return failures.stream().anyMatch(f->f.source.distance(source)<1&&f.destination.distance(destination)<1);
    }
    public synchronized void clear(){failures.clear();}
}
