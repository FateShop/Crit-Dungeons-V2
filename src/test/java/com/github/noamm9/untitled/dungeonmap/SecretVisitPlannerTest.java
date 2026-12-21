package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import static com.github.noamm9.untitled.dungeonmap.SecretVisitPlanner.Kind.*;

public final class SecretVisitPlannerTest {
    public static void run() {
        var targets = List.of(
            new SecretVisitPlanner.Target("lever", LEVER, Set.of(), 10),
            new SecretVisitPlanner.Target("chest", CHEST, Set.of("lever"), 0),
            new SecretVisitPlanner.Target("bat", BAT, Set.of(), 200),
            new SecretVisitPlanner.Target("item", ITEM, Set.of(), 1),
            new SecretVisitPlanner.Target("key", REDSTONE_KEY, Set.of(), 2),
            new SecretVisitPlanner.Target("essence", WITHER_ESSENCE, Set.of("key"), 0));
        var plan = SecretVisitPlanner.order("entry", targets, Set.of(), Set.of("item"),
            (from, to) -> to.equals("bat") ? Double.POSITIVE_INFINITY : 5.0);
        if (!plan.order().equals(List.of("key","essence","lever","chest")) ||
            !plan.unresolved().equals(Set.of("bat","item"))) throw new AssertionError(plan);
        var revisit = SecretVisitPlanner.order("chest",targets,Set.copyOf(plan.order()),Set.of(),(from,to)->10);
        if (!revisit.order().equals(List.of("item","bat")) || !revisit.unresolved().isEmpty())
            throw new AssertionError(revisit);
    }
}
