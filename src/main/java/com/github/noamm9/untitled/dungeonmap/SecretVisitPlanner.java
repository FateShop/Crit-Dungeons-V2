package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import java.util.function.ToDoubleBiFunction;

/** Orders actionable secret waypoints using travel and interaction cost estimates. */
public final class SecretVisitPlanner {
    public enum Kind { CHEST, ITEM, BAT, LEVER, REDSTONE_KEY, WITHER_ESSENCE }
    public record Target(String id, Kind kind, Set<String> prerequisites, double actionMillis) {
        public Target {
            Objects.requireNonNull(id);
            Objects.requireNonNull(kind);
            prerequisites = Set.copyOf(prerequisites);
            if (!Double.isFinite(actionMillis) || actionMillis < 0) throw new IllegalArgumentException("Invalid action cost");
        }
    }
    public record Plan(List<String> order, Set<String> unresolved) {}

    /** Unreachable edges have infinite cost. Deferred drops stay unresolved until observed. */
    public static Plan order(String start, Collection<Target> targets, Set<String> confirmed,
                             Set<String> deferred, ToDoubleBiFunction<String,String> travelMillis) {
        var remaining = new TreeMap<String,Target>();
        for (var target : targets) {
            if (remaining.putIfAbsent(target.id(), target) != null) throw new IllegalArgumentException("Duplicate waypoint " + target.id());
        }
        var visited = new HashSet<>(confirmed);
        remaining.keySet().removeAll(confirmed);
        var order = new ArrayList<String>();
        String current = start;
        while (!remaining.isEmpty()) {
            Target best = null;
            double lowest = Double.POSITIVE_INFINITY;
            for (var target : remaining.values()) {
                if (deferred.contains(target.id()) || !visited.containsAll(target.prerequisites())) continue;
                double travel = travelMillis.applyAsDouble(current, target.id());
                if (travel < 0) throw new IllegalArgumentException("Negative travel cost");
                double cost = travel + target.actionMillis();
                if (cost < lowest) {
                    best = target;
                    lowest = cost;
                }
            }
            if (best == null) break;
            current = best.id();
            remaining.remove(current);
            visited.add(current);
            order.add(current);
        }
        return new Plan(List.copyOf(order), Set.copyOf(remaining.keySet()));
    }
}
