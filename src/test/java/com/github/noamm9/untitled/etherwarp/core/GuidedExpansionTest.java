package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Deterministic work-budget reproduction of a promising portal hidden by a wide expansion. */
public final class GuidedExpansionTest {
    private static final Block GOAL=new Block(900,0,0);
    private static final class WideGraph implements Graph {
        final int via,batch;int edges;
        WideGraph(int via,int batch){this.via=via;this.batch=batch;}
        public Iterable<Block> candidates(Vec source,BooleanSupplier stop) {
            if(source.x()!=0)return List.of(GOAL);
            var list=new ArrayList<Block>();list.add(GOAL);
            for(int i=1;i<900;i++)list.add(new Block(i,0,0));
            return list;
        }
        public Result edge(Vec source,Block target,BooleanSupplier stop) {
            edges++;
            boolean valid=source.x()==0?target.x()==via:source.x()==via&&target.equals(GOAL);
            return new Result(valid?new Aim(target,target.origin(),new Rotation(0,0),target.origin(),source):null,null,1);
        }
        public int candidateBatchSize(){return batch;}
        public boolean certified(){return false;}
    }
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void run() {
        var search=new EtherwarpPathSearch();
        var old=new WideGraph(1,Integer.MAX_VALUE);
        var starved=search.searchGuided(new Vec(0,0,0),GOAL,null,old,1,2000,2000,()->old.edges>=100,p->{});
        check(starved.steps().isEmpty(),"Whole-list expansion should reproduce work-budget exhaustion");
        var sliced=new WideGraph(1,8);
        var found=search.searchGuided(new Vec(0,0,0),GOAL,null,sliced,1,2000,2000,()->sliced.edges>=100,p->{});
        check(found.steps().size()==2&&sliced.edges<=9,"Expand the discovered portal before 900 blocked candidates");
        check(found.expanded()==2,"Resumable work must not inflate expanded-node accounting");
        var late=new WideGraph(850,8);
        var detour=search.searchGuided(new Vec(0,0,0),GOAL,null,late,1,2000,2000,()->false,p->{});
        check(detour.steps().size()==2&&detour.steps().getFirst().target().x()==850,"Deferred candidates must remain available for detours");
        var replay=new WideGraph(850,8);Vec position=new Vec(0,0,0);
        for(Aim aim:detour.steps()) {
            check(replay.edge(position,aim.target(),()->false).aim()!=null,"Each returned transition must have an actual edge");
            position=aim.landing();
        }
        var canceled=new WideGraph(850,8);
        var stopped=search.searchGuided(new Vec(0,0,0),GOAL,null,canceled,1,2000,2000,()->canceled.edges>=10,p->{});
        check(stopped.steps().isEmpty()&&stopped.status()==Status.SEARCH_INCOMPLETE,"Cancellation must stop deferred expansion without publishing a partial route");
        var bfs=new WideGraph(850,8);
        var exhaustive=search.search(new Vec(0,0,0),GOAL,null,bfs,1,2000,2000,()->false,p->{});
        check(exhaustive.steps().size()==2,"Ordinary BFS must retain exhaustive expansion despite guided batch preference");
        System.out.println("Guided expansion: wide-graph starvation, retained detours, witness replay, cancellation and BFS isolation passed; old="+old.edges+" edges without route, sliced="+sliced.edges+" edges to route.");
    }
}
