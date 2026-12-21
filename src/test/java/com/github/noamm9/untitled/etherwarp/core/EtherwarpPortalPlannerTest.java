package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.*;

public final class EtherwarpPortalPlannerTest {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static final EtherwarpRules RULES=new EtherwarpRules(61,true,false,false,1.62,.6,1.8,128);
    public static void run() {
        // A nearby goal behind a long wall requires moving far AWAY from it first.
        // Exercise a dense large-room grid, not just a direct ray or sparse island layout.
        int detourSize=64,detourHeight=13;
        short[] detourCells=new short[detourSize*detourHeight*detourSize];
        for(int z=-15;z<=47;z++)for(int x=-15;x<=47;x++) {
            detourCells[((0+1)*detourSize+z+16)*detourSize+x+16]=1;
            if(x==0&&z<=40)for(int y=1;y<=10;y++)detourCells[((y+1)*detourSize+z+16)*detourSize+x+16]=1;
        }
        var detourWorld=new EtherwarpWorldSnapshot(new Block(-16,-1,-16),detourSize,detourHeight,detourSize,detourCells,List.of(Cell.AIR,Cell.SOLID),1);
        var detourLayout=new Layout(List.of(new Room("large-detour",List.of(new Tile(0,0),new Tile(32,0),new Tile(0,32),new Tile(32,32)),11)),List.of());
        var detourStart=new Vec(-5.5,1,5.5);var detourGoal=new Block(5,0,5);
        var detour=EtherwarpPortalPlanner.plan(detourStart,detourGoal,detourWorld,RULES,detourLayout,Map.of(),600,10000,()->false,true);
        check(detour!=null&&!detour.route().steps().isEmpty(),"Dense refinement must find a detour away from a nearby blocked goal");
        check(detour.route().steps().stream().anyMatch(a->a.landing().z()>40),"Route must really go around the far end of the wall");
        check(detour.route().steps().getLast().target().equals(detourGoal),"Detour must finish at the requested goal");
        for(var aim:detour.route().steps())check(new EtherwarpTargeting().trace(aim.sourceEye(),aim.rotation().direction(),detourWorld,RULES).block().equals(aim.target()),"Every detour hop needs a valid ray witness");
        System.out.println("DENSE DETOUR FIXTURE: "+detour.route().rays()+" rays, "+detour.route().expanded()+" expanded, "+detour.route().steps().size()+" hops");
        var layout=layout();var path=EtherwarpPortalPlanner.corridor("A","E",layout);
        check(path.equals(List.of("A","B","C","D","E")),"Room graph must follow the door connections");
        check(EtherwarpPortalPlanner.corridor("E","A",layout).equals(List.of("E","D","C","B","A")),"Door graph is bidirectional");
        check(EtherwarpPortalPlanner.corridor("A","unknown",layout).isEmpty(),"Unknown room must not get an invented corridor");
        check(EtherwarpPortalPlanner.corridor("C","C",layout).equals(List.of("C")),"Same-room fast planning remains available");
        check(!RULES.rejectsLocalPose(1.27,1.62,true,false,true),"Packet-plan sneak transition must not cancel a ready automatic route");
        check(!RULES.rejectsLocalPose(1.27,1.62,false,true,true),"Sneaking while the solver runs must not cancel its modeled eye");
        check(RULES.rejectsLocalPose(1.27,1.62,false,false,true),"Passive manual guidance must still detect a changed local eye");
        check(RULES.rejectsLocalPose(.4,1.62,true,true,false),"Unsupported poses must still stop automatic planning");
        check(RULES.rejectsLocalPose(Double.NaN,1.62,true,true,true),"Non-finite eye height must never be accepted");
        var world=world(false);var start=new Vec(.5,1,.5);var goal=new Block(64,0,64);
        long began=System.nanoTime();
        var fast=EtherwarpPortalPlanner.plan(start,goal,world,RULES,layout,Map.of(),2000,10000,()->false);
        long coldMs=(System.nanoTime()-began)/1_000_000;
        check(fast!=null&&fast.rooms()==5,"Route should be limited to the five-room corridor");
        check(fast.route().status()==EtherwarpPathSearch.Status.ROUTE_FOUND_UNVERIFIED,"Sparse room route must be found on real corridor geometry");
        check(fast.route().steps().getLast().target().equals(goal),"Route must reach the actual destination");
        var targeting=new EtherwarpTargeting();
        var reverse=EtherwarpPortalPlanner.plan(new Vec(64.5,1,64.5),new Block(0,0,0),world,RULES,layout,Map.of(),600,10000,()->false);
        check(reverse!=null&&!reverse.route().steps().isEmpty(),"Actual reverse room travel must still connect the corridor");
        for(var aim:reverse.route().steps())check(targeting.trace(aim.sourceEye(),aim.rotation().direction(),world,RULES).block().equals(aim.target()),"Reverse travel must keep validated witnesses");
        for(var aim:fast.route().steps()) {
            var hit=targeting.trace(aim.sourceEye(),aim.rotation().direction(),world,RULES);
            check(!hit.unknown()&&aim.target().equals(hit.block()),"Every sparse edge must retrace against real geometry");
        }
        var crouchRules=new EtherwarpRules(61,true,false,false,1.27,.6,1.8,768);
        var crouched=EtherwarpPortalPlanner.plan(start,goal,world,crouchRules,layout,Map.of(),1000,10000,()->false);
        check(crouched.route().status()==EtherwarpPathSearch.Status.ROUTE_FOUND_UNVERIFIED,"AOTE crouching-eye model must traverse the corridor");
        var closed=EtherwarpPortalPlanner.plan(start,goal,world(true),RULES,layout,Map.of(),1000,10000,()->false);
        check(closed!=null&&closed.route().steps().isEmpty(),"Closed doorway must never be bypassed through a wall");
        var canceled=EtherwarpPortalPlanner.plan(start,goal,world,RULES,layout,Map.of(),1000,10000,()->true);
        check(canceled!=null&&canceled.route().steps().isEmpty(),"Canceled waypoint preparation must not publish a partial route");
        check(EtherwarpPortalPlanner.plan(start,goal,world,RULES,new Layout(List.of(),List.of()),Map.of(),1000,10000,()->false)==null,"Missing map must be reported to the bounded orchestrator");
        var zero=EtherwarpDungeonSearch.search(start,new Block(0,0,0),world,RULES,new Layout(List.of(),List.of()),Map.of(),30000,10000,()->false);
        check(zero.route().status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN&&zero.route().steps().isEmpty(),"Already-at-goal must stay zero-hop even without a room map");
        var nodeLimited=EtherwarpPortalPlanner.plan(start,goal,world,RULES,layout,Map.of(),600,1,()->false);
        check(nodeLimited.outcome().equals("NODE_BUDGET"),"Node budget exhaustion must be distinguishable in logs");
        var bounded=EtherwarpDungeonSearch.search(start,goal,world,RULES,layout,Map.of(),30000,10000,()->false);
        check(!bounded.route().steps().isEmpty()&&bounded.stage().equals("room-waypoints"),"Configured 30-second budget must still use only the bounded room solver");
        var obstruction=EtherwarpDungeonSearch.search(start,goal,world(true),RULES,layout,Map.of(),30000,10000,()->false);
        check(obstruction.route().steps().isEmpty()&&obstruction.refined()!=null,"Closed door should try corridor refinement without escalating globally");
        check(obstruction.route().detail().startsWith("Bounded room search incomplete"),"Map controller must receive a nearby-goal retry signal");
        check(obstruction.quick().outcome().equals("WAYPOINTS_EXHAUSTED"),"Logs should distinguish sparse exhaustion from timeout");
        var missing=EtherwarpDungeonSearch.search(start,goal,world,RULES,new Layout(List.of(),List.of()),Map.of(),30000,10000,()->false);
        check(missing.route().steps().isEmpty()&&missing.route().detail().startsWith("Room map incomplete"),"Missing map must stop explicitly instead of launching broad search");
        var doorway=EtherwarpDungeonSearch.search(new Vec(16.5,1,.5),goal,world,RULES,layout,Map.of(),600,10000,()->false);
        check(!doorway.route().steps().isEmpty(),"Standing in a doorway must not lose room identity");
        var baffleWorld=world(false,true);
        var refined=EtherwarpPortalPlanner.plan(start,goal,baffleWorld,RULES,layout,Map.of(),600,10000,()->false,true);
        check(!refined.route().steps().isEmpty()&&refined.waypoints()>fast.waypoints(),"Dense local refinement must offer additional valid room waypoints");
        for(var aim:refined.route().steps())check(targeting.trace(aim.sourceEye(),aim.rotation().direction(),baffleWorld,RULES).block().equals(aim.target()),"Refinement must not pass through the new baffle wall");
        var islandLayout=new Layout(List.of(new Room("islands",List.of(new Tile(0,0)),8)),List.of());
        int size=32,height=12;short[] islandCells=new short[size*height*size];
        for(var b:List.of(new Block(0,0,0),new Block(4,0,2),new Block(7,0,6),new Block(11,0,8),new Block(12,0,12)))
            islandCells[((b.y()+2)*size+b.z()+16)*size+b.x()+16]=1;
        var islandWorld=new EtherwarpWorldSnapshot(new Block(-16,-2,-16),size,height,size,islandCells,List.of(Cell.AIR,Cell.SOLID),1);
        var shortRules=new EtherwarpRules(6,true,false,false,1.62,.6,1.8,128);var islandGoal=new Block(12,0,12);
        var fixedGrid=EtherwarpPortalPlanner.plan(start,islandGoal,islandWorld,shortRules,islandLayout,Map.of(),250,10000,()->false);
        check(fixedGrid.route().steps().isEmpty(),"Fixed grid fixture must actually miss the required off-grid supports");
        long adaptiveBegan=System.nanoTime();
        var adaptive=EtherwarpDungeonSearch.search(start,islandGoal,islandWorld,shortRules,islandLayout,Map.of(),600,10000,()->false);
        check(!adaptive.route().steps().isEmpty()&&adaptive.stage().equals("room-refinement"),"Actual outgoing witnesses must recover an off-grid route");
        for(var aim:adaptive.route().steps())check(targeting.trace(aim.sourceEye(),aim.rotation().direction(),islandWorld,shortRules).block().equals(aim.target()),"Off-grid refinement must retain real ray witnesses");
        var shortCrouch=new EtherwarpRules(6,true,false,false,1.27,.6,1.8,128);
        // A visible support just outside the known room must be excluded, not looked up as null in List.of().
        int fringeSize=64;short[] fringeCells=new short[fringeSize*height*fringeSize];
        for(var b:List.of(new Block(0,0,0),new Block(4,0,2),new Block(7,0,6),new Block(11,0,8),new Block(12,0,12),new Block(17,0,8)))
            fringeCells[((b.y()+2)*fringeSize+b.z()+16)*fringeSize+b.x()+16]=1;
        var fringeWorld=new EtherwarpWorldSnapshot(new Block(-16,-2,-16),fringeSize,height,fringeSize,fringeCells,List.of(Cell.AIR,Cell.SOLID),1);
        var fringe=EtherwarpPortalPlanner.plan(start,islandGoal,fringeWorld,shortRules,islandLayout,Map.of(),2000,10000,()->false,true);
        check(fringe!=null&&!fringe.route().steps().isEmpty(),"Visible out-of-map supports must not crash refinement of a valid in-room route");
        check(fringe.route().steps().stream().noneMatch(a->a.target().equals(new Block(17,0,8))),"Out-of-room support leaked into the selected corridor");
        var adaptiveCrouch=EtherwarpDungeonSearch.search(start,islandGoal,islandWorld,shortCrouch,islandLayout,Map.of(),600,10000,()->false);
        check(!adaptiveCrouch.route().steps().isEmpty(),"Off-grid local discovery must also work from the AOTE crouching eye");
        System.out.println("OFF-GRID REFINEMENT: "+((System.nanoTime()-adaptiveBegan)/1_000_000)+"ms "+adaptive.route().rays()+" rays, "+adaptive.route().steps().size()+" hops");
        long warmBegan=System.nanoTime();
        var warm=EtherwarpPortalPlanner.plan(start,goal,world,RULES,layout,Map.of(),2000,10000,()->false);
        long warmMs=(System.nanoTime()-warmBegan)/1_000_000;
        var hints=layout.doors().stream().map(d->new Vec(d.x()+.5,.5,d.z()+.5)).toList();
        var oldGraph=new EtherwarpRayGraph(world,RULES,goal,hints,2048);
        long oldBegan=System.nanoTime();
        var old=new EtherwarpPathSearch().search(start,goal,new Vec(64.5,1,64.5),oldGraph,1,1000,10000,()->false,p->{});
        long oldMs=(System.nanoTime()-oldBegan)/1_000_000;
        check(warm.route().rays()<oldGraph.totalRays(),"Room waypoints should reduce visibility work on the multi-room fixture");
        System.out.println("ROOM CORRIDOR BENCHMARK: cold="+coldMs+"ms warm="+warmMs+"ms "+warm.route().rays()+" rays/"+warm.route().expanded()+" expanded; broad="+oldMs+"ms "+oldGraph.totalRays()+" rays/"+old.expanded()+" expanded "+old.status()+"; fixture only, not Hypixel timing");
        System.out.println("PASS room-corridor planner: "+checks+" checks");
    }
    private static Layout layout() {
        return new Layout(List.of(new Room("A",List.of(new Tile(0,0)),6),new Room("B",List.of(new Tile(32,0)),6),
            new Room("C",List.of(new Tile(32,32)),6),new Room("D",List.of(new Tile(64,32)),6),new Room("E",List.of(new Tile(64,64)),6)),
            List.of(new Door("A","B",16,0,true),new Door("B","C",32,16,false),new Door("C","D",48,32,true),new Door("D","E",64,48,false)));
    }
    private static EtherwarpWorldSnapshot world(boolean closed) {return world(closed,false);}
    private static EtherwarpWorldSnapshot world(boolean closed,boolean baffle) {
        int sx=97,sy=10,sz=97;Block min=new Block(-16,-1,-16);short[] cells=new short[sx*sy*sz];
        for(int y=1;y<=5;y++)for(int z=-16;z<=80;z++)for(int x=-16;x<=80;x++) {
            final int xx=x,zz=z;
            boolean inside=layout().rooms().stream().flatMap(r->r.tiles().stream()).anyMatch(t->Math.abs(xx-t.x())<=15&&Math.abs(zz-t.z())<=15);
            if(y<=4)for(var door:layout().doors())if(!(closed&&door.a().equals("A"))) {
                if(door.alongX()?Math.abs(x-door.x())<=1&&Math.abs(z-door.z())<=1:Math.abs(z-door.z())<=1&&Math.abs(x-door.x())<=1)inside=true;
            }
            if(baffle&&x==25&&z>=-15&&z<=15&&z!=5)inside=false;
            if(inside)cells[((y-min.y())*sz+z-min.z())*sx+x-min.x()]=1;
        }
        return new EtherwarpWorldSnapshot(min,sx,sy,sz,cells,List.of(Cell.SOLID,Cell.AIR),1);
    }
}
