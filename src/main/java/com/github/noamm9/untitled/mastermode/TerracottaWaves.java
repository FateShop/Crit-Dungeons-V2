package com.github.noamm9.untitled.mastermode;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Per-pedestal generations avoid counting each of the many individual mobs as a wave. */
public final class TerracottaWaves {
    private final Map<Long, Integer> generations = new HashMap<>();
    private final Set<Long> dead = new HashSet<>();
    private int phase;
    private boolean active;
    public void start() { if (!active) { reset(); active = true; phase = 1; } }
    public void finish() { reset(); }
    public void reset() { generations.clear(); dead.clear(); phase = 0; active = false; }
    public int phase() { return phase; }
    public void block(long position, boolean oldPot, boolean newPot) {
        if (!active || oldPot == newPot) return;
        if (newPot) {
            generations.putIfAbsent(position, 1);
            dead.add(position);
        } else if (dead.remove(position)) {
            int generation = generations.merge(position, 1, Integer::sum);
            phase = Math.min(5, Math.max(phase, generation));
        }
    }
}
