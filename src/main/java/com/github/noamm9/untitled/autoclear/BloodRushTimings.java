package com.github.noamm9.untitled.autoclear;

import java.util.*;
import java.util.function.LongSupplier;

/** Exclusive monotonic wall-clock splits. Failed route time is moved, never copied. */
public final class BloodRushTimings {
    private final LongSupplier clock;
    private final LinkedHashMap<String, Long> totals = new LinkedHashMap<>();
    private Map<String, Long> attempt;
    private long last;
    private boolean running, recalculating;
    private String current = "Controller / scanning", failure = "";
    private int failures;
    private static final Set<String> ROUTE = Set.of("Calculating", "Recalculating", "Waiting for Packets", "Waiting for landing", "Etherwarp movement", "Terrain capture / validation");
    public BloodRushTimings() { this(() -> System.nanoTime()/1_000_000); }
    public BloodRushTimings(LongSupplier clock) { this.clock=clock; }
    public void start() {
        totals.clear();
        for(String label: List.of("HyperionSpam", "Mage beam / Ice Spray", "Waiting for Packets", "Waiting for landing", "Calculating", "Recalculating", "Failed Route", "Terrain capture / validation", "Etherwarp movement", "Room / mob scanning", "Waiting for room clear", "Key pickup / spawn", "Door interaction / opening", "Entrance gate", "Loadout / inventory", "Infinileap", "Health recovery", "Paused / revival", "Retry backoff", "Controller / scanning")) totals.put(label,0L);
        running=true;last=clock.getAsLong();current="Controller / scanning";failures=0;failure="";attempt=null;recalculating=false;
    }
    private void flush() {
        if(!running)return;
        long now=clock.getAsLong();totals.merge(current,Math.max(0,now-last),Long::sum);last=now;
    }
    public void state(String label) { if(running){flush();current=label;} }
    public void beginRoute() { if(running){flush();attempt=new LinkedHashMap<>(totals);} }
    public void routeFailed(String reason) {
        if(!running || attempt==null)return;
        flush();long failed=0;
        for(String label:ROUTE) {
            long delta=totals.getOrDefault(label,0L)-attempt.getOrDefault(label,0L);
            if(delta>0){totals.merge(label,-delta,Long::sum);failed+=delta;}
        }
        totals.merge("Failed Route",failed,Long::sum);attempt=null;failures++;failure=reason;recalculating=true;
        current="Controller / scanning";
    }
    public void routeSucceeded() { attempt=null;recalculating=false; }
    public boolean recalculating() { return recalculating; }
    public void stop() { flush();running=false;attempt=null; }
    public boolean hasRun() { return !totals.isEmpty(); }
    public String current() { return current; }
    public int failures() { return failures; }
    public String failure() { return failure; }
    public Map<String,Long> snapshot() { flush();return Collections.unmodifiableMap(new LinkedHashMap<>(totals)); }
}
