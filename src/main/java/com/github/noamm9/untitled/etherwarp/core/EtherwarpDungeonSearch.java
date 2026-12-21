package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Dungeon requests never escalate to the whole-world outward-ray search. */
public final class EtherwarpDungeonSearch {
    public record Result(EtherwarpPathSearch.Route route,EtherwarpPortalPlanner.Attempt quick,
                         EtherwarpPortalPlanner.Attempt refined,String stage) {}
    private static boolean found(EtherwarpPortalPlanner.Attempt attempt) {
        return attempt!=null&&(attempt.route().status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN||!attempt.route().steps().isEmpty());
    }
    public static Result search(Vec start,Block goal,EtherwarpWorldSnapshot world,EtherwarpRules rules,
                                EtherwarpPortalPlanner.Layout layout,Map<Block,Double> scores,long configuredBudget,
                                int maxNodes,BooleanSupplier canceled) {
        long budget=Math.max(1,Math.min(600,configuredBudget)),began=System.nanoTime(),deadline=began+budget*1_000_000;
        var landing=new EtherwarpLandingValidator().validate(goal,world,rules);
        if(landing.valid()&&start.distance(landing.feet())<.05)
            return new Result(new EtherwarpPathSearch.Route(EtherwarpPathSearch.Status.OPTIMAL_PROVEN,List.of(),
                "Already at destination; zero teleports",0,0,world.revision),null,null,"already-at-goal");
        var quick=EtherwarpPortalPlanner.plan(start,goal,world,rules,layout,scores,Math.min(250,budget),maxNodes,canceled);
        if(found(quick))return new Result(quick.route(),quick,null,"room-waypoints");
        EtherwarpPortalPlanner.Attempt refined=null;
        long remaining=Math.min(350,(deadline-System.nanoTime())/1_000_000);
        if(quick!=null&&!canceled.getAsBoolean()&&remaining>0)
            refined=EtherwarpPortalPlanner.plan(start,goal,world,rules,layout,scores,remaining,maxNodes,canceled,true);
        if(found(refined))return new Result(combine(refined.route(),quick),quick,refined,"room-refinement");
        EtherwarpPortalPlanner.Attempt discovered=null;
        long discoveryRemaining=(deadline-System.nanoTime())/1_000_000;
        if(refined!=null&&!canceled.getAsBoolean()&&discoveryRemaining>=40) {
            discovered=EtherwarpPortalPlanner.plan(start,goal,world,rules,layout,scores,discoveryRemaining,maxNodes,canceled,true,true);
            if(found(discovered))return new Result(combine(combine(discovered.route(),refined),quick),quick,discovered,"room-ray-refinement");
        }
        if(quick==null&&!canceled.getAsBoolean()&&System.nanoTime()<deadline) {
            var direct=new EtherwarpTargeting().findValidEtherwarpAim(start,goal,world,rules,
                ()->canceled.getAsBoolean()||System.nanoTime()>=deadline);
            if(direct.aim()!=null)return new Result(new EtherwarpPathSearch.Route(EtherwarpPathSearch.Status.ROUTE_FOUND_UNVERIFIED,
                List.of(direct.aim()),"Direct validated witness; room map incomplete; Hypixel mechanics unverified",1,direct.rays(),world.revision),null,null,"direct");
        }
        String reason=canceled.getAsBoolean()?"Canceled":quick==null?"Room map incomplete: no known connected source/destination corridor":
            "Bounded room search incomplete: quick="+quick.outcome()+", refinement="+(refined==null?"not started":refined.outcome())+
            ", rayRefinement="+(discovered==null?"not started":discovered.outcome())+"; try another nearby landing or load missing room terrain";
        long rays=(quick==null?0:quick.route().rays())+(refined==null?0:refined.route().rays())+(discovered==null?0:discovered.route().rays());
        int expanded=(quick==null?0:quick.route().expanded())+(refined==null?0:refined.route().expanded())+(discovered==null?0:discovered.route().expanded());
        return new Result(new EtherwarpPathSearch.Route(EtherwarpPathSearch.Status.SEARCH_INCOMPLETE,List.of(),reason,
            expanded,rays,world.revision),quick,refined,"room-incomplete");
    }
    private static EtherwarpPathSearch.Route combine(EtherwarpPathSearch.Route result,EtherwarpPortalPlanner.Attempt quick) {
        return new EtherwarpPathSearch.Route(result.status(),result.steps(),result.detail(),
            result.expanded()+quick.route().expanded(),result.rays()+quick.route().rays(),result.revision());
    }
}
