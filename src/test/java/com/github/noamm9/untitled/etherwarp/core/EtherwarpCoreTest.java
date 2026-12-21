package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** No Minecraft, mocks of Minecraft, or test-framework dependencies. Failures fail Gradle check. */
public final class EtherwarpCoreTest {
    private static int passed;
    private static final Vec START=new Vec(.5,1,.5);
    private static final EtherwarpRules RULES=new EtherwarpRules(61,true,false,false,1.62,.6,1.8,2048);
    public static void main(String[] args) {
        EtherwarpFixtureReplay.selfTest();
        try { PacketSourceTrackerTest.run(); } catch(Exception e) { throw new AssertionError(e); }
        AutomationTrafficBudgetTest.run();
        AutomationSafetyTest.run();
        com.github.noamm9.untitled.dungeonmap.SecretVisitPlannerTest.run();
        EtherwarpConnectivityTest.run();
        RoomAirOpennessTest.run();
        EtherwarpHeatmapStateTest.run();
        EtherwarpPortalPlannerTest.run();
        GuidedExpansionTest.run();
        com.github.noamm9.untitled.dev.PrismRestartPlanTest.run();
        com.github.noamm9.untitled.dev.DeveloperControlProtocolTest.run();
        com.github.noamm9.untitled.dev.MortMenuPolicyTest.run();
        EtherwarpItemGuardTest.run();
        test("recovery waypoint must have a validated onward ray to the original block",()->{
            Fixture f=new Fixture();
            for(int x=-3;x<=16;x++)for(int z=-3;z<=12;z++)f.put(new Block(x,0,z),Cell.SOLID);
            Block goal=new Block(10,0,0);
            var tried=new HashSet<Block>();
            var detour=EtherwarpDetourPlanner.find(START,goal,f.world(),RULES,tried,b->true,()->false);
            check(detour!=null,"valid two-leg recovery missing");
            eq(detour.steps().size(),2);eq(detour.steps().get(1).target(),goal);
            var targeting=new EtherwarpTargeting();
            for(var aim:detour.steps())eq(targeting.trace(aim.sourceEye(),aim.rotation().direction(),f.world(),RULES).block(),aim.target());
            tried.add(detour.via());
            var next=EtherwarpDetourPlanner.find(START,goal,f.world(),RULES,tried,b->true,()->false);
            check(next!=null&&!tried.contains(next.via()),"failed alternate must not be repeated");
            for(int i=0;tried.size()<10;i++)tried.add(new Block(i,10,10));
            check(EtherwarpDetourPlanner.find(START,goal,f.world(),RULES,tried,b->true,()->false)==null,"ten-attempt cap ignored");
        });
        test("recovery rejects reachable alternates that cannot reach the original goal",()->{
            Fixture f=new Fixture();
            for(int x=-4;x<=16;x++)for(int z=-4;z<=30;z++)f.put(new Block(x,0,z),Cell.SOLID);
            for(int z=-5;z<35;z++)for(int y=-2;y<16;y++)f.put(new Block(5,y,z),Cell.SOLID);
            check(EtherwarpDetourPlanner.find(START,new Block(10,0,0),f.world(),RULES,Set.of(),b->true,()->false)==null,"one reachable leg was incorrectly accepted");
            check(EtherwarpDetourPlanner.find(START,new Block(10,0,0),f.world(),RULES,Set.of(),b->true,()->true)==null,"canceled recovery must not produce a route");
        });
        test("recovery requires unchanged reconciled position and fewer than ten attempts",()->{
            check(EtherwarpDetourPlanner.canRecover(START,START,0),"stable initial recovery rejected");
            check(EtherwarpDetourPlanner.canRecover(START,START,9),"tenth alternate must be allowed");
            check(!EtherwarpDetourPlanner.canRecover(START,START,10),"eleventh alternate must be rejected");
            check(!EtherwarpDetourPlanner.canRecover(START,START.add(new Vec(1,0,0)),0),"unexpected movement must stop recovery");
            check(!EtherwarpDetourPlanner.canRecover(START,new Vec(Double.NaN,1,1),0),"invalid position must stop recovery");
            check(!EtherwarpDetourPlanner.canRecover(null,START,0),"missing sent position must stop recovery");
        });
        test("NPC landing exclusions reject occupied supports and head landings without changing terrain",()->{
            Fixture f=new Fixture();Block occupied=new Block(10,0,0),nearby=new Block(12,0,0),head=new Block(10,3,0);
            f.put(occupied,Cell.SOLID);f.put(nearby,Cell.SOLID);f.put(head,Cell.SOLID);
            var original=f.world();var boxes=new ArrayList<Box>();boxes.add(new Box(9.95,.5,-.05,11.05,4.5,1.05));
            var blocked=original.withLandingExclusions(boxes);boxes.clear();
            var validator=new EtherwarpLandingValidator();
            eq(validator.validate(occupied,blocked,RULES).rejection(),"NPC landing exclusion");
            eq(validator.validate(head,blocked,RULES).rejection(),"NPC landing exclusion");
            check(validator.validate(nearby,blocked,RULES).valid(),"adjacent safe support was excluded");
            check(validator.validate(occupied,original,RULES).valid(),"dynamic exclusion mutated cached terrain");
            check(validator.validate(occupied,blocked.withLandingExclusions(List.of()),RULES).valid(),"removed NPC exclusion persisted");
            eq(blocked.get(occupied),original.get(occupied));
        });
        test("slime is never a destination or intermediate landing while adjacent stone remains usable",()->{
            Fixture f=new Fixture();Block slime=new Block(10,0,0);Block stone=new Block(12,0,0);
            f.put(slime,new Cell(true,false,true,List.of(Box.FULL),List.of(Box.FULL),false,true));
            f.put(stone,Cell.SOLID);
            var validator=new EtherwarpLandingValidator();
            for(boolean surface:new boolean[]{false,true}) {
                var r=new EtherwarpRules(61,true,false,surface,1.27,.6,1.8,2048);
                eq(validator.validate(slime,f.world(),r).rejection(),"Slime landing blacklisted");
                check(new EtherwarpTargeting().findValidEtherwarpAim(START,slime,f.world(),r,()->false).aim()==null,"slime entered waypoint graph");
                check(validator.validate(stone,f.world(),r).valid(),"adjacent stone must remain valid");
            }
        });
        test("automatic routes reject experimental rays through partial cell gaps",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            Box post=new Box(0,0,0,1,1,.2);
            f.put(new Block(5,1,0),new Cell(true,false,true,List.of(post),List.of(post)));
            var preview=new EtherwarpRules(61,true,true,true,1.27,.6,1.8,2048);
            Vec eye=preview.eyeAt(START);Rotation rotation=Geometry.aim(eye,new Vec(10,.5,.5));
            var targeting=new EtherwarpTargeting();
            eq(targeting.trace(eye,rotation.direction(),f.world(),preview).block(),goal);
            eq(targeting.trace(eye,rotation.direction(),f.world(),preview.forExecution()).block(),new Block(5,1,0));
            check(!preview.forExecution().shapeTargeting()&&!preview.forExecution().surfaceLanding(),"execution must use pinned helper geometry");
            check(preview.shapeTargeting()&&preview.surfaceLanding(),"experimental preview settings are not mutated");
            near(preview.forExecution().eyeHeight(),preview.eyeHeight());
        });
        test("carpets and carpet-covered supports are never landing candidates",()->{
            Fixture f=new Fixture();Block carpet=new Block(10,1,0);Block support=new Block(10,0,0);
            Box thin=new Box(0,0,0,1,.0625,1);
            f.put(support,Cell.SOLID);
            f.put(carpet,new Cell(true,false,true,List.of(thin),List.of(thin),true));
            var validator=new EtherwarpLandingValidator();
            for(boolean surface:new boolean[]{false,true}) {
                var r=new EtherwarpRules(61,true,true,surface,1.27,.6,1.8,2048);
                eq(validator.validate(carpet,f.world(),r).rejection(),"Carpet landing blacklisted");
                eq(validator.validate(support,f.world(),r).rejection(),"Carpet landing blacklisted");
                check(new EtherwarpTargeting().findValidEtherwarpAim(START,carpet,f.world(),r,()->false).aim()==null,"carpet entered graph");
            }
            f.put(carpet,Cell.AIR);
            check(validator.validate(support,f.world(),RULES).valid(),"bare support should remain usable");
        });
        test("modeled sneak eye remains independent of standing camera and upstream local pose",()->{
            var crouch=new EtherwarpRules(61,true,true,false,1.27,.6,1.8,2048);
            Vec modeled=crouch.eyeAt(START);
            near(modeled.y(),START.y()+1.27);
            check(modeled.distance(RULES.eyeAt(START))>.34,"standing camera must differ from modeled crouch ray");
            for(double localEye : new double[]{1.62f, 1.27f, 1.45f, 0.85f}) {
                Vec fallback=EtherwarpRules.upstreamFeetForEye(modeled, localEye);
                Vec effective=fallback.add(new Vec(0,localEye,0));
                near(effective.distance(modeled),0);
            }
        });
        test("fixed sneak-eye route survives manual crouch without admitting unsupported poses",()->{
            var crouch=new EtherwarpRules(61,true,true,false,1.27,.6,1.8,2048);
            check(!crouch.rejectsLocalPose(1.27,1.62,true,false,true),"crouching must not discard a fixed sneak-eye route");
            check(!crouch.rejectsLocalPose(1.62,1.27,true,false,true),"standing again does not change the fixed modeled ray");
            check(crouch.rejectsLocalPose(.4,1.62,true,false,false),"swimming/crawling must still invalidate the route");
            check(crouch.rejectsLocalPose(1.27,1.62,false,false,true),"current-eye conduit route still invalidates a real eye-height change");
        });
        test("crouch guidance retains doorway witness blocked from standing camera",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            Box ledge=new Box(0,.5,0,1,1,1);
            f.put(new Block(5,1,0),new Cell(true,false,true,List.of(ledge),List.of(ledge)));
            var r=new EtherwarpRules(61,true,true,false,1.27,.6,1.8,2048);
            var targeting=new EtherwarpTargeting();var world=f.world();Vec eye=r.eyeAt(START);
            Rotation rotation=Geometry.aim(eye,new Vec(10,.5,.5));
            Hit hit=targeting.trace(eye,rotation.direction(),world,r);
            eq(hit.block(),goal);
            var witness=new Aim(goal,hit.point(),rotation,new Vec(10.5,1,.5),eye);
            Vec standing=RULES.eyeAt(START);
            eq(targeting.trace(standing,Geometry.aim(standing,witness.point()).direction(),world,r).block(),new Block(5,1,0));
            var guidance=targeting.revalidateAim(START,witness,world,r,()->false).aim();
            check(guidance!=null,"modeled crouch guidance must remain valid while local camera is standing");
            eq(guidance.sourceEye(),eye);eq(guidance.rotation(),rotation);
        });
        test("direct one teleport",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            var route=search(f.world(),goal,START,RULES);
            eq(route.steps().size(),1);eq(route.status(),Status.ROUTE_FOUND_UNVERIFIED);
        });
        test("outside range rejected",()->{
            Fixture f=new Fixture();Block goal=new Block(63,0,0);f.put(goal,Cell.SOLID);
            check(aim(f,goal)==null,"Outside range accepted");
        });
        test("quick visibility pass respects ray cap",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            for(int y=-2;y<8;y++)for(int z=-3;z<4;z++)f.put(new Block(5,y,z),Cell.SOLID);
            var quick=new EtherwarpRules(61,true,false,false,1.62,.6,1.8,24);
            var result=new EtherwarpTargeting().findValidEtherwarpAim(START,goal,f.world(),quick,()->false);
            check(result.aim()==null,"Quick pass crossed wall");check(result.rays()<=24,"Quick pass exceeded cap");
        });
        test("inclusive exact range boundary",()->{
            Fixture f=new Fixture();Block goal=new Block(61,2,0);f.put(goal,Cell.SOLID);
            var targeting=new EtherwarpTargeting();var world=f.world();
            var eye=new Vec(0,2.5,.5);
            eq(targeting.trace(eye,new Vec(1,0,0),world,RULES).block(),goal);
            check(targeting.trace(new Vec(-.001,2.5,.5),new Vec(1,0,0),world,RULES).block()==null,"Range overflow");
        });
        test("solid obstacle blocks direct",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            for(int y=-2;y<8;y++)for(int z=-3;z<4;z++)f.put(new Block(5,y,z),Cell.SOLID);
            var result=new EtherwarpTargeting().findValidEtherwarpAim(START,goal,f.world(),RULES,()->false);
            check(result.aim()==null,"Ray crossed wall");check(result.reason().contains("unresolved"),"A miss claimed proof");
        });
        test("two teleport BFS",()->checkChain(2));
        test("three teleport BFS",()->checkChain(3));
        test("two-hop real geometry",()->checkGeometryChain(2));
        test("three-hop real geometry",()->checkGeometryChain(3));
        test("diagonal teleport",()->{
            Fixture f=new Fixture();Block goal=new Block(20,0,20);f.put(goal,Cell.SOLID);check(aim(f,goal)!=null,"Diagonal rejected");
        });
        test("vertical teleport through one block ceiling",()->{
            Fixture f=new Fixture();Block goal=new Block(0,10,0);f.put(goal,Cell.SOLID);
            var aim=aim(f,goal);check(aim!=null,"Underside target rejected");near(aim.landing().y(),11);
            check(aim.rotation().pitch()<-85,"Vertical target must be above the player");
            eq(new EtherwarpTargeting().trace(aim.sourceEye(),aim.rotation().direction(),f.world(),RULES).block(),goal);
        });
        test("bottom slab landing modes",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,new Cell(true,false,true,List.of(new Box(0,0,0,1,.5,1)),List.of(new Box(0,0,0,1,.5,1))));
            var world=f.world();var validator=new EtherwarpLandingValidator();
            near(validator.validate(goal,world,RULES).feet().y(),1);
            var surface=new EtherwarpRules(61,true,true,true,1.62,.6,1.8,2048);
            near(validator.validate(goal,world,surface).feet().y(),.5);
            check(new EtherwarpTargeting().findValidEtherwarpAim(START,goal,world,surface,()->false).aim()!=null,"Slab not targetable");
            check(!validator.validate(goal,world,new EtherwarpRules(61,false,false,false,1.62,.6,1.8,2048)).valid(),"Disabled slab accepted");
        });
        test("insufficient headroom",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);f.put(goal.above(2),Cell.SOLID);
            check(aim(f,goal)==null,"Head obstruction ignored");
        });
        test("partial visibility center blocked",()->{
            Fixture f=slit(.62,.68);Block goal=new Block(10,0,0);
            var r=shapeRules();var targeting=new EtherwarpTargeting();var world=f.world();Vec eye=START.add(new Vec(0,1.62,0));
            check(!goal.equals(targeting.trace(eye,Geometry.aim(eye,new Vec(10,.5,.5)).direction(),world,r).block()),"Center not blocked in fixture");
            var result=targeting.findValidEtherwarpAim(START,goal,world,r,()->false);
            check(result.aim()!=null,"Visible face portion missed");
        });
        test("very narrow opening from occluder boundaries",()->{
            Fixture f=slit(.6382,.6384);Block goal=new Block(10,0,0);var r=shapeRules();
            var result=new EtherwarpTargeting().findValidEtherwarpAim(START,goal,f.world(),r,()->false);
            check(result.aim()!=null,"Boundary-derived narrow opening missed");
            eq(new EtherwarpTargeting().trace(result.aim().sourceEye(),result.aim().rotation().direction(),f.world(),r).block(),goal);
        });
        test("near-corner ray and float rotation roundtrip",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);Vec eye=new Vec(.5,2.62,.5);
            var rotation=Geometry.aim(eye,new Vec(10.00001,.999,.999));
            eq(new EtherwarpTargeting().trace(eye,rotation.direction(),f.world(),RULES).block(),goal);
        });
        test("fewer teleports even when farther",()->{
            Block s=new Block(0,0,0),a=new Block(0,0,40),b=new Block(5,0,0),c=new Block(10,0,0),g=new Block(15,0,0);
            Map<Block,List<Block>> edges=Map.of(s,List.of(b,a),a,List.of(g),b,List.of(c),c,List.of(g));
            var result=graphSearch(s,g,edges,true);
            eq(result.steps().size(),2);eq(result.steps().getFirst().target(),a);
            double longer=0;Vec last=s.origin();for(var step:result.steps()){longer+=last.distance(step.landing());last=step.landing();}
            check(longer>15,"Fixture didn't distinguish geometric distance");
        });
        test("major Minecraft yaw and pitch conventions",()->{
            Vec eye=new Vec(0,0,0);near(Geometry.aim(eye,new Vec(0,0,1)).yaw(),0);
            near(Geometry.aim(eye,new Vec(1,0,0)).yaw(),-90);near(Geometry.aim(eye,new Vec(-1,0,0)).yaw(),90);
            near(Math.abs(Geometry.aim(eye,new Vec(0,0,-1)).yaw()),180);
            near(Geometry.aim(eye,new Vec(0,1,0)).pitch(),-90);near(Geometry.aim(eye,new Vec(0,-1,0)).pitch(),90);
        });
        test("zero teleports when already at destination",()->{
            Fixture f=new Fixture();Block goal=new Block(0,0,0);f.put(goal,Cell.SOLID);var result=search(f.world(),goal,START,RULES);
            eq(result.status(),Status.OPTIMAL_PROVEN);eq(result.steps().size(),0);
        });
        test("unreachable certified oracle",()->{
            var result=graphSearch(new Block(0,0,0),new Block(1,0,0),Map.of(),true);
            eq(result.status(),Status.NO_ROUTE_PROVEN);
        });
        test("unreachable sampled graph is incomplete",()->{
            var result=graphSearch(new Block(0,0,0),new Block(1,0,0),Map.of(),false);
            eq(result.status(),Status.SEARCH_INCOMPLETE);
        });
        test("unknown terrain never raycast as air",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);f.put(new Block(5,2,0),Cell.UNKNOWN);
            var hit=new EtherwarpTargeting().trace(new Vec(.5,2.5,.5),new Vec(1,0,0),f.world(),RULES);check(hit.unknown(),"Unknown was traversed");
        });
        test("search cancellation",()->{
            var result=new EtherwarpPathSearch().search(START,new Block(3,0,0),null,emptyGraph(true),1,1000,100,()->true,p->{});
            eq(result.status(),Status.SEARCH_INCOMPLETE);check(result.detail().contains("Cancelled"),"Cancellation not explained");
        });
        test("time budget",()->{
            var result=new EtherwarpPathSearch().search(START,new Block(3,0,0),null,emptyGraph(true),1,0,100,()->false,p->{});
            eq(result.status(),Status.SEARCH_INCOMPLETE);
        });
        test("landing index memory budget is explicit",()->{
            Fixture f=new Fixture();f.put(new Block(1,0,0),Cell.SOLID);f.put(new Block(2,0,0),Cell.SOLID);
            Block unknownGoal=new Block(70,0,0);
            var result=new EtherwarpPathSearch().search(START,unknownGoal,null,new SnapshotGraph(f.world(),RULES,unknownGoal,1),1,10000,100,()->false,p->{});
            eq(result.status(),Status.SEARCH_INCOMPLETE);check(result.detail().contains("memory budget"),"Index cap not explained");
        });
        test("snapshot immutable and revision invalidation",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);var old=f.world();
            f.put(goal,Cell.AIR);var changed=f.world();check(old.get(goal).equals(Cell.SOLID),"Snapshot mutated");
            check(changed.get(goal).equals(Cell.AIR),"New geometry missing");
            check(new EtherwarpLandingValidator().validate(goal,old,RULES).valid(),"Old test fixture invalid");
            check(!new EtherwarpLandingValidator().validate(goal,changed,RULES).valid(),"Changed target remained valid");
            // The client controller rejects old generation tokens and clears all graph caches on block events.
            eq(old.revision,42L);
        });
        test("vanilla outline differs from upstream cell targeting",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,new Cell(true,false,true,List.of(new Box(0,0,0,1,.5,1)),List.of(new Box(0,0,0,1,.5,1))));
            Vec eye=new Vec(.5,.75,.5);var targeting=new EtherwarpTargeting();
            eq(targeting.trace(eye,new Vec(1,0,0),f.world(),RULES).block(),goal);
            check(targeting.trace(eye,new Vec(1,0,0),f.world(),shapeRules()).block()==null,"Shape mode used whole cell");
        });
        test("transparent exception independent of collision",()->{
            Fixture f=new Fixture();Block ignored=new Block(5,2,0),goal=new Block(10,2,0);
            f.put(ignored,new Cell(true,true,false,List.of(Box.FULL),List.of(Box.FULL)));f.put(goal,Cell.SOLID);
            eq(new EtherwarpTargeting().trace(new Vec(.5,2.5,.5),new Vec(1,0,0),f.world(),RULES).block(),goal);
        });
        test("world and clearance boundaries",()->{
            Fixture f=new Fixture();Block goal=new Block(10,19,0);f.put(goal,Cell.SOLID);
            check(!new EtherwarpLandingValidator().validate(goal,f.world(),RULES).valid(),"Unknown headroom accepted");
            check(!f.world().get(new Block(-1000,0,0)).known(),"Outside snapshot fabricated");
        });
        test("random directed graphs match independent exhaustive BFS",()->{
            Random random=new Random(319);
            for(int trial=0;trial<200;trial++) {
                int count=12;Map<Block,List<Block>> edges=new HashMap<>();
                for(int i=0;i<count;i++){var out=new ArrayList<Block>();for(int j=0;j<count;j++)if(i!=j&&random.nextDouble()<.18)out.add(new Block(j,0,0));edges.put(new Block(i,0,0),out);}
                int expected=oracle(edges,count);
                var result=graphSearch(new Block(0,0,0),new Block(count-1,0,0),edges,true);
                if(expected<0)eq(result.status(),Status.NO_ROUTE_PROVEN);else{eq(result.steps().size(),expected);eq(result.status(),Status.OPTIMAL_PROVEN);}
            }
        });
        test("synthetic complete geometry graph agrees with exhaustive BFS",()->{
            Fixture f=new Fixture();List<Block> nodes=List.of(new Block(0,0,0),new Block(20,0,20),new Block(40,0,0),new Block(62,0,20));
            for(Block b:nodes)f.put(b,Cell.SOLID);var world=f.world();var targeting=new EtherwarpTargeting();
            // Independent full adjacency matrix; edge existence uses a verified witness ray, not BFS's candidate iterator.
            Map<Block,List<Block>> edges=new HashMap<>();
            for(Block from:nodes){var out=new ArrayList<Block>();for(Block to:nodes)if(!from.equals(to)){
                Vec eye=new Vec(from.x()+.5,2.62,from.z()+.5);var hit=targeting.trace(eye,Geometry.aim(eye,to.origin().add(new Vec(.5,.999,.5))).direction(),world,RULES);
                if(to.equals(hit.block()))out.add(to);
            }edges.put(from,out);}
            var exact=graphSearch(nodes.getFirst(),nodes.getLast(),edges,true);
            var actual=search(world,nodes.getLast(),START,RULES);
            eq(actual.steps().size(),exact.steps().size());
        });
        test("invalid rules are rejected",()->{
            boolean rejected=false;try{new EtherwarpRules(62,true,false,false,1.62,.6,1.8,100);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"Range >61 allowed");
        });
        test("short manual teleport advances waypoint",()->eq(EtherwarpRouteProgression.classify(new Vec(0,1,0),new Vec(1,1,0),new Vec(1,1,0)),EtherwarpRouteProgression.Movement.ARRIVED));
        test("wrong teleport marks route deviated",()->eq(EtherwarpRouteProgression.classify(new Vec(0,1,0),new Vec(8,1,0),new Vec(3,1,0)),EtherwarpRouteProgression.Movement.DEVIATED));
        test("vertical tolerance prevents wrong floor arrival",()->eq(EtherwarpRouteProgression.classify(new Vec(0,1,0),new Vec(1,1.5,0),new Vec(1,1,0)),EtherwarpRouteProgression.Movement.WAITING));
        test("only unsent preparation can authorize a bounded geometry replan",()->{
            var controller=new EtherwarpRunController(1500,0);
            check(!controller.canReplanBeforeUse(),"Idle must not authorize retry");
            controller.start(2,0,0);check(controller.canReplanBeforeUse(),"Unsent initial hop can replan");
            controller.prepared(0);check(controller.canReplanBeforeUse(),"Unsent prepared hop can replan");
            controller.sent(new Vec(1,1,1),150);check(!controller.canReplanBeforeUse(),"Pending teleport must never authorize a duplicate use");
            controller.confirm(new Vec(1,1,1),200);check(!controller.canReplanBeforeUse(),"Acknowledgement must finish advancing before another preparation");
            eq(controller.poll(200),EtherwarpRunController.Action.ADVANCE);
            check(controller.canReplanBeforeUse(),"Next unsent hop after confirmed arrival can replan");
            controller.prepared(200);controller.sent(new Vec(2,1,1),200);controller.poll(1700);
            check(!controller.canReplanBeforeUse(),"Timeout cannot authorize retrying an uncertain teleport");
        });
        test("run waits for server confirmation without repeat clicks",()->{
            var run=new EtherwarpRunController(3000,400);run.start(2,0,0);
            eq(run.poll(0),EtherwarpRunController.Action.PREPARE);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            eq(run.poll(10),EtherwarpRunController.Action.WAIT);eq(run.poll(2000),EtherwarpRunController.Action.WAIT);eq(run.step(),0);
        });
        test("run advances only after confirmation and cooldown",()->{
            var run=new EtherwarpRunController(3000,400);run.start(2,0,0);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            run.confirm(new Vec(10,1,0),100);eq(run.poll(499),EtherwarpRunController.Action.WAIT);
            eq(run.poll(500),EtherwarpRunController.Action.ADVANCE);eq(run.step(),1);eq(run.poll(501),EtherwarpRunController.Action.PREPARE);
        });
        test("run stops on wrong server landing",()->{
            var run=new EtherwarpRunController(3000,400);run.start(2,0,0);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            run.confirm(new Vec(8,1,0),100);eq(run.poll(100),EtherwarpRunController.Action.FAILED);check(!run.active(),"Wrong landing kept running");
        });
        test("run times out without retry",()->{
            var run=new EtherwarpRunController(3000,400);run.start(2,0,0);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            eq(run.poll(3000),EtherwarpRunController.Action.FAILED);eq(run.poll(5000),EtherwarpRunController.Action.FAILED);
        });
        test("run cancellation prevents further use",()->{
            var run=new EtherwarpRunController(3000,400);run.start(2,0,0);run.stop("Cancelled");
            run.confirm(new Vec(10,1,0),100);eq(run.poll(200),EtherwarpRunController.Action.FAILED);
        });
        test("run ignores confirmations before item use",()->{
            var run=new EtherwarpRunController(3000,400);run.start(1,0,0);run.confirm(new Vec(10,1,0),0);
            eq(run.poll(0),EtherwarpRunController.Action.PREPARE);
        });
        test("run finishes last confirmed step",()->{
            var run=new EtherwarpRunController(3000,400);run.start(1,0,0);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            run.confirm(new Vec(10,1,0),100);eq(run.poll(500),EtherwarpRunController.Action.FINISHED);check(!run.active(),"Run did not finish");
        });
        test("run rejects duplicate item use",()->{
            var run=new EtherwarpRunController(3000,400);run.start(1,0,0);run.prepared(-150);run.sent(new Vec(10,1,0),0);
            boolean rejected=false;try{run.sent(new Vec(10,1,0),20);}catch(IllegalStateException e){rejected=true;}check(rejected,"Duplicate send accepted");
        });
        test("run stages sneak and aim before item use",()->{
            var run=new EtherwarpRunController(3000,400);run.start(1,0,0);
            eq(run.poll(0),EtherwarpRunController.Action.PREPARE);run.prepared(0);
            eq(run.poll(49),EtherwarpRunController.Action.WAIT);eq(run.poll(50),EtherwarpRunController.Action.SEND);
            boolean rejected=false;try{run.sent(new Vec(10,1,0),49);}catch(IllegalStateException e){rejected=true;}
            check(rejected,"Use allowed before sneak/aim settling");
            run.sent(new Vec(10,1,0),150);eq(run.poll(151),EtherwarpRunController.Action.WAIT);
        });
        test("run cancellation during preparation never requests item use",()->{
            var run=new EtherwarpRunController(3000,400);run.start(1,0,0);run.prepared(0);run.stop("Cancelled");
            eq(run.poll(150),EtherwarpRunController.Action.FAILED);check(!run.active(),"Prepared state survived cancellation");
        });
        test("packet sneak pose transition does not invalidate a run",()->{
            check(!RULES.rejectsEyeHeight(1.27,true,true),"Expected sneak transition rejected");
            check(!RULES.rejectsEyeHeight(1.62,true,true),"Expected standing transition rejected");
        });
        test("passive guidance still invalidates changed eye height",()->{
            check(RULES.rejectsEyeHeight(1.27,false,true),"Passive stale eye accepted");
            check(!RULES.rejectsEyeHeight(1.62,false,true),"Unchanged guidance eye rejected");
        });
        test("packet run still rejects unsupported poses",()->{
            check(RULES.rejectsEyeHeight(.4,true,false),"Swimming/flying pose accepted");
            check(RULES.rejectsEyeHeight(Double.NaN,true,true),"Invalid eye accepted");
        });
        test("outward graph keeps direct route and uncertainty",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            var world=f.world();var graph=new EtherwarpRayGraph(world,RULES,goal,List.of(),2048);
            var result=new EtherwarpPathSearch().search(START,goal,new Vec(10.5,1,.5),graph,42,10000,1000,()->false,p->{});
            eq(result.steps().size(),1);eq(result.status(),Status.ROUTE_FOUND_UNVERIFIED);check(graph.totalRays()<100,"Direct route unnecessarily generated sphere");
        });
        test("outward witnesses retrace and discovery cache reuses rays",()->{
            Fixture f=new Fixture();for(int x=0;x<60;x++)for(int z=-4;z<30;z++)f.put(new Block(x,0,z),Cell.SOLID);
            var world=f.world();Block goal=new Block(70,0,0);var graph=new EtherwarpRayGraph(world,RULES,goal,List.of(),512);
            int valid=0;for(Block next:graph.candidates(START,()->false))if(!next.equals(goal)){
                var edge=graph.edge(START,next,()->false);check(edge.aim()!=null,"Discovered edge missing witness");
                eq(new EtherwarpTargeting().trace(edge.aim().sourceEye(),edge.aim().rotation().direction(),world,RULES).block(),next);valid++;
            }
            check(valid>10,"Floor discovery insufficient");long before=graph.totalRays();
            for(Block ignored:graph.candidates(START,()->false)){}eq(graph.totalRays(),before);
        });
        test("outward graph honors cancellation",()->{
            Fixture f=new Fixture();var graph=new EtherwarpRayGraph(f.world(),RULES,new Block(70,0,0),List.of(),2048);
            var result=new EtherwarpPathSearch().search(START,new Block(70,0,0),null,graph,1,10000,1000,()->true,p->{});
            eq(result.status(),Status.SEARCH_INCOMPLETE);
        });
        test("dense room expansion ray budget comparison",()->{
            Fixture f=new Fixture();for(int x=0;x<60;x++)for(int z=-4;z<30;z++)f.put(new Block(x,0,z),Cell.SOLID);
            for(int y=1;y<16;y++)for(int z=-4;z<30;z++)f.put(new Block(15,y,z),Cell.SOLID);
            var world=f.world();Block goal=new Block(40,0,10);var cheap=new EtherwarpRules(61,true,false,false,1.62,.6,1.8,24);
            var old=new SnapshotGraph(world,cheap,goal);long oldRays=0,start=System.nanoTime();
            for(Block next:old.candidates(START,()->false))oldRays+=old.edge(START,next,()->false).rays();
            long oldMs=(System.nanoTime()-start)/1_000_000;
            var fast=new EtherwarpRayGraph(world,cheap,goal,List.of(),2048);start=System.nanoTime();
            for(Block next:fast.candidates(START,()->false))fast.edge(START,next,()->false);
            long newMs=(System.nanoTime()-start)/1_000_000;
            check(fast.totalRays()<oldRays,"Ray work was not reduced");
            System.out.println("DENSE ROOM BENCHMARK old="+oldRays+" rays/"+oldMs+"ms outward="+fast.totalRays()+" rays/"+newMs+"ms (one expansion, old uses only 24 samples)");
        });
        test("room hints enable directed multi-hop witnesses",()->{
            Fixture f=new Fixture(180);for(int i=0;i<=3;i++)f.put(new Block(i*50,0,0),Cell.SOLID);
            var world=f.world();Block goal=new Block(150,0,0);
            var hints=List.of(new Vec(50.5,.99,.5),new Vec(100.5,.99,.5));
            var graph=new EtherwarpRayGraph(world,RULES,goal,hints,2048);
            var route=new EtherwarpPathSearch().search(START,goal,new Vec(150.5,1,.5),graph,42,10000,10000,()->false,p->{});
            eq(route.steps().size(),3);eq(route.status(),Status.ROUTE_FOUND_UNVERIFIED);
            for(var aim:route.steps())eq(new EtherwarpTargeting().trace(aim.sourceEye(),aim.rotation().direction(),world,RULES).block(),aim.target());
        });
        test("outward graph retains detailed narrow goal targeting",()->{
            Fixture f=slit(.6382,.6384);var world=f.world();Block goal=new Block(10,0,0);
            var graph=new EtherwarpRayGraph(world,shapeRules(),goal,List.of(),2048);
            var route=new EtherwarpPathSearch().search(START,goal,new Vec(10.5,1,.5),graph,42,10000,1000,()->false,p->{});
            eq(route.steps().size(),1);eq(route.status(),Status.ROUTE_FOUND_UNVERIFIED);
        });
        test("sampled exhaustion reports unknown coverage",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            var graph=new EtherwarpRayGraph(f.world(),RULES,goal,List.of(),128);
            for(Block ignored:graph.candidates(START,()->false)){}
            check(graph.limitations().contains("snapshot-boundary encounters"),"Missing bounded-world diagnostic");
            check(graph.limitations().contains("not proof of impossibility"),"Exhaustion wrongly certified");
        });
        test("aim can be reacquired after server landing height offset",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            var crouch=new EtherwarpRules(61,true,false,false,1.27,.6,1.8,24);
            var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(.5,1.05,.5),goal,f.world(),crouch,()->false).aim();
            check(aim!=null,"Actual-eye witness missing");
            eq(new EtherwarpTargeting().trace(aim.sourceEye(),aim.rotation().direction(),f.world(),crouch).block(),goal);
        });
        test("persistent terrain retains distant sections without filling unknown gap",()->{
            var cache=new EtherwarpTerrainCache(4);
            putSection(cache,new Block(-20,4,-8),Cell.SOLID);putSection(cache,new Block(20,4,-8),Cell.AIR);
            var map=cache.snapshot();check(map.get(new Block(-320,64,-128)).known(),"Far old section lost");
            check(map.get(new Block(320,64,-128)).known(),"New section missing");
            check(!map.get(new Block(0,64,-128)).known(),"Unknown corridor invented");
            eq(map.cellCount(),8192);
        });
        test("persistent snapshots isolate later invalidation and world reset",()->{
            var cache=new EtherwarpTerrainCache(4);var key=new Block(-2,4,-2);putSection(cache,key,Cell.SOLID);
            var old=cache.snapshot();long before=cache.revision();cache.invalidateChunk(-2,-2);
            check(cache.revision()>before,"Change not versioned");check(old.get(new Block(-32,64,-32)).known(),"Worker snapshot changed");
            check(!cache.snapshot().get(new Block(-32,64,-32)).known(),"Invalidated section retained");
            putSection(cache,key,Cell.AIR);cache.clear();eq(cache.size(),0);
        });
        test("persistent cache has bounded retention",()->{
            var cache=new EtherwarpTerrainCache(1);putSection(cache,new Block(0,0,0),Cell.AIR);putSection(cache,new Block(1,0,0),Cell.AIR);
            eq(cache.size(),1);check(!cache.snapshot().get(new Block(0,0,0)).known(),"Eviction failed");
        });
        test("long route crosses multiple recorded sections",()->{
            var cache=new EtherwarpTerrainCache(32);
            for(int cx=0;cx<=12;cx++)for(int cy=0;cy<=1;cy++){
                short[] data=new short[4096];
                if(cy==0)for(int z=0;z<16;z++)for(int x=0;x<16;x++)data[z*16+x]=1;
                var key=new Block(cx,cy,0);
                cache.put(key,new EtherwarpWorldSnapshot(new Block(cx*16,cy*16,0),16,16,16,data,List.of(Cell.AIR,Cell.SOLID),0));
            }
            var world=cache.snapshot();Block goal=new Block(190,0,8);
            var hints=List.of(new Vec(50.5,.99,8.5),new Vec(100.5,.99,8.5),new Vec(150.5,.99,8.5));
            var result=new EtherwarpPathSearch().search(new Vec(.5,1,8.5),goal,new Vec(190.5,1,8.5),
                new EtherwarpRayGraph(world,RULES,goal,hints,256),0,10000,10000,()->false,p->{});
            eq(result.status(),Status.ROUTE_FOUND_UNVERIFIED);check(result.steps().size()>=4,"61-block range bypassed");
        });
        test("route guard ignores unrelated section invalidation",()->{
            var cache=new EtherwarpTerrainCache(8);putFloorSection(cache);putSection(cache,new Block(10,0,10),Cell.AIR);
            var world=cache.snapshot();var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),world,RULES,()->false).aim();
            check(aim!=null,"Guard fixture missing aim");var guard=new EtherwarpRouteGuard(world,List.of(aim));
            cache.invalidate(new Block(10,0,10));check(!guard.changed(cache.snapshot()),"Unrelated update invalidated route");
        });
        test("route guard detects support changes and rejects unsafe geometry",()->{
            var cache=new EtherwarpTerrainCache(8);putFloorSection(cache);var world=cache.snapshot();
            var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),world,RULES,()->false).aim();
            check(aim!=null,"Guard fixture missing aim");var guard=new EtherwarpRouteGuard(world,List.of(aim));
            putSection(cache,new Block(0,0,0),Cell.SOLID);
            check(guard.changed(cache.snapshot()),"Relevant update missed");
            check(!EtherwarpRouteGuard.validate(List.of(aim),cache.snapshot(),RULES),"Blocked route accepted");
        });
        test("harmless section recapture is revalidated rather than replanned",()->{
            var cache=new EtherwarpTerrainCache(8);putFloorSection(cache);var world=cache.snapshot();
            var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),world,RULES,()->false).aim();
            var guard=new EtherwarpRouteGuard(world,List.of(aim));putFloorSection(cache);
            check(guard.changed(cache.snapshot()),"Replacement identity not seen");
            check(EtherwarpRouteGuard.validate(List.of(aim),cache.snapshot(),RULES),"Equivalent route rejected");
        });
        test("unrelated cache eviction does not invalidate route",()->{
            var cache=new EtherwarpTerrainCache(2);putSection(cache,new Block(10,0,10),Cell.AIR);putFloorSection(cache);
            var world=cache.snapshot();var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),world,RULES,()->false).aim();
            var guard=new EtherwarpRouteGuard(world,List.of(aim));putSection(cache,new Block(20,0,20),Cell.AIR);
            check(!guard.changed(cache.snapshot()),"Unrelated eviction invalidated route");
        });
        test("zero interval chains only after acknowledgement with no repeated preparation delay",()->{
            var run=new EtherwarpRunController(3000,0);run.start(3,0,0);run.prepared(0);
            eq(run.poll(49),EtherwarpRunController.Action.WAIT);run.sent(new Vec(10,1,0),50);
            eq(run.poll(151),EtherwarpRunController.Action.WAIT);
            run.confirm(new Vec(10,1,0),200);eq(run.poll(200),EtherwarpRunController.Action.ADVANCE);
            run.prepared(200);eq(run.poll(200),EtherwarpRunController.Action.SEND);run.sent(new Vec(20,1,0),200);
            eq(run.poll(201),EtherwarpRunController.Action.WAIT);
            run.confirm(new Vec(20,1,0),250);eq(run.poll(250),EtherwarpRunController.Action.ADVANCE);
            run.prepared(250);run.sent(new Vec(30,1,0),250);run.confirm(new Vec(30,1,0),300);
            eq(run.poll(300),EtherwarpRunController.Action.FINISHED);
        });
        test("zero interval still times out rather than bursting additional uses",()->{
            var run=new EtherwarpRunController(3000,0);run.start(2,0,0);run.prepared(0);run.sent(new Vec(10,1,0),150);
            eq(run.poll(3149),EtherwarpRunController.Action.WAIT);eq(run.poll(3150),EtherwarpRunController.Action.FAILED);eq(run.step(),0);
        });
        test("speculative queue sends a bounded batch without waiting for acknowledgements",()->{
            var q=new EtherwarpPredictionQueue(4);q.start(6,0);
            for(int i=1;i<=4;i++){check(q.canSend(),"Batch blocked by per-hop acknowledgement");q.enqueue(new Vec(i*10,1,0),0);}
            check(!q.canSend(),"Unbounded speculative burst");eq(q.confirmed(),0);eq(q.pending(),4);eq(q.predicted(),new Vec(40,1,0));
            check(q.confirm(10,new Vec(10,1,0)),"Valid acknowledgement rejected");check(q.canSend(),"Window did not reopen");
        });
        test("automatic chains batch five hops at one timestamp within existing traffic caps",()->{
            check(EtherwarpChainPolicy.automaticBatch(5,true,false,false),"Automatic multi-hop route stayed on per-hop confirmation");
            check(!EtherwarpChainPolicy.automaticBatch(1,true,false,false),"Single hop timing must remain unchanged");
            check(!EtherwarpChainPolicy.automaticBatch(5,false,false,false),"Disabled chaining must remain disabled");
            check(!EtherwarpChainPolicy.automaticBatch(5,true,true,false)&&!EtherwarpChainPolicy.automaticBatch(5,true,false,true),"NoRotate ownership conflict must not be bypassed");
            var q=new EtherwarpPredictionQueue(EtherwarpChainPolicy.MAX_PENDING);q.start(6,0);
            var budget=new AutomationTrafficBudget();for(int i=0;i<3;i++)budget.recordWrite(1000,false);
            for(int i=1;i<=5;i++) {
                check(q.canSend(),"Artificial four-hop window remained");
                check(budget.acquire(1,1000,true),"Five-hop batch should fit with three protocol writes");
                q.enqueue(new Vec(i*10,1,0),1000);
                Object use=new Object();budget.recordQueued(use,1000,true);budget.recordWrite(use,1000,true);
            }
            eq(q.next(),5);eq(q.confirmed(),0);eq(q.pending(),5);
            check(!budget.acquire(1,1000,true),"Same-tick chaining must still honor eight total packets per 100ms");
            check(!q.complete(),"Sent predictions must not count as server-confirmed completion");
            for(int i=1;i<=5;i++)check(q.confirm(i,new Vec(i*10,1,0)),"Batched landing was not reconciled in order");
        });
        test("speculative queue confirms ordered landings and ignores duplicate packet IDs",()->{
            var q=new EtherwarpPredictionQueue(4);q.start(2,0);q.enqueue(new Vec(10,1,0),0);q.enqueue(new Vec(20,1,0),0);
            check(q.confirm(1,new Vec(10,1.05,0)),"Offset acknowledgement rejected");
            check(q.confirm(1,new Vec(10,1.05,0)),"Duplicate acknowledgement rejected");eq(q.confirmed(),1);eq(q.pending(),1);
            check(!q.complete(),"Prediction called confirmed too early");check(q.confirm(2,new Vec(20,1,0)),"Final acknowledgement rejected");check(q.complete(),"Completion missing");
        });
        test("speculative mismatch drops all pending predictions",()->{
            var q=new EtherwarpPredictionQueue(4);q.start(2,0);q.enqueue(new Vec(10,1,0),0);q.enqueue(new Vec(20,1,0),0);
            check(!q.confirm(1,new Vec(5,1,0)),"Wrong prediction accepted");eq(q.pending(),0);check(!q.canSend(),"Mismatch continued chain");check(!q.complete(),"Failure called success");
        });
        test("speculative timeout stops without retries",()->{
            var q=new EtherwarpPredictionQueue(4);q.start(2,0);q.enqueue(new Vec(10,1,0),0);q.expire(3000);
            check(!q.canSend(),"Timed out chain continued");check(!q.failure().isEmpty(),"No timeout diagnostic");eq(q.pending(),0);
        });
        test("speculative stop clears camera prediction and pending work",()->{
            var q=new EtherwarpPredictionQueue(4);q.start(2,0);q.enqueue(new Vec(10,1,0),0);q.stop();
            check(q.predicted()==null,"Stale visual prediction retained");check(!q.canSend(),"Stopped chain continued");
        });
        test("packet diagnostics separates baseline run and post-run counts",()->{
            var meter=new PacketTrafficMeter();meter.record("Rot",1000);meter.record("KeepAlive",2000);meter.begin("confirmed",5000);
            eq(meter.baseline().get("Rot"),1L);meter.record("UseItem",5100);meter.record("Rot",5200);meter.end(5500);
            meter.record("KeepAlive",6000);eq(meter.run().get("UseItem"),1L);eq(meter.after().get("KeepAlive"),1L);
            check(!meter.run().containsKey("KeepAlive"),"Baseline/post traffic mixed into run");
        });
        test("packet diagnostics post window terminates and end is idempotent",()->{
            var meter=new PacketTrafficMeter();meter.begin("confirmed",0);meter.end(1000);meter.end(2000);
            meter.record("Rot",11000);meter.record("Rot",11001);eq(meter.after().get("Rot"),1L);
            check(meter.complete(11001),"Post recording never finished");
        });
        test("packet diagnostics preserves totals for long runs",()->{
            var meter=new PacketTrafficMeter();meter.begin("confirmed",0);
            for(int i=0;i<1000;i++)meter.record("Rot",i*100L);
            eq(meter.run().get("Rot"),1000L);check(meter.summary(100000).contains("peak_packets_per_100ms"),"Burst metric missing");
        });
        test("packet diagnostics does not lose concurrent network counts",()->{
            var meter=new PacketTrafficMeter();meter.begin("confirmed",0);var workers=new ArrayList<Thread>();
            for(int i=0;i<4;i++){var thread=new Thread(()->{for(int n=0;n<2000;n++)meter.record("Rot",1000);});workers.add(thread);thread.start();}
            for(var thread:workers)try{thread.join();}catch(InterruptedException e){throw new AssertionError(e);}
            eq(meter.run().get("Rot"),8000L);
        });
        test("same-section distant block change leaves aiming ray and landing valid",()->{
            var cache=new EtherwarpTerrainCache(8);putFloorSection(cache);var before=cache.snapshot();
            var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),before,RULES,()->false).aim();
            short[] data=new short[4096];Arrays.fill(data,0,256,(short)1);data[(8*16+14)*16+14]=1;
            cache.put(new Block(0,0,0),new EtherwarpWorldSnapshot(new Block(0,0,0),16,16,16,data,List.of(Cell.AIR,Cell.SOLID),0));
            var guard=new EtherwarpRouteGuard(before,List.of(aim));check(guard.changed(cache.snapshot()),"Updated section not detected");
            check(EtherwarpRouteGuard.validate(List.of(aim),cache.snapshot(),RULES),"Unrelated block caused false obstruction");
        });
        test("dirty missing route section is distinguishable from recaptured obstruction",()->{
            var cache=new EtherwarpTerrainCache(8);putFloorSection(cache);var before=cache.snapshot();
            var aim=new EtherwarpTargeting().findValidEtherwarpAim(new Vec(2.5,1,2.5),new Block(10,0,2),before,RULES,()->false).aim();
            var guard=new EtherwarpRouteGuard(before,List.of(aim));cache.invalidate(new Block(0,0,0));
            check(!guard.missingSections(cache.snapshot()).isEmpty(),"Dirty section should wait for capture");
            putSection(cache,new Block(0,0,0),Cell.SOLID);
            check(guard.missingSections(cache.snapshot()).isEmpty(),"Recaptured obstruction mistaken for missing data");
            check(!EtherwarpRouteGuard.validate(List.of(aim),cache.snapshot(),RULES),"Obstruction not rejected");
        });
        test("execution preserves a narrow planner witness that 24 samples cannot rediscover",()->{
            Fixture f=slit(.6382,.6384);Block goal=new Block(10,0,0);var full=shapeRules();var targeting=new EtherwarpTargeting();
            var witness=targeting.findValidEtherwarpAim(START,goal,f.world(),full,()->false).aim();
            check(witness!=null,"Full planner did not find narrow witness");
            var cheap=new EtherwarpRules(full.range(),true,true,true,full.eyeHeight(),.6,1.8,24);
            check(targeting.findValidEtherwarpAim(START,goal,f.world(),cheap,()->false).aim()==null,"Fixture must defeat old 24-ray re-search");
            var checked=targeting.revalidateAim(START,witness,f.world(),cheap,()->false);
            check(checked.aim()!=null,"Saved narrow witness discarded");eq(checked.rays(),1);
            eq(targeting.trace(checked.aim().sourceEye(),checked.aim().rotation().direction(),f.world(),cheap).block(),goal);
        });
        test("changed execution eye uses full visibility fallback after stale witnesses fail",()->{
            Fixture f=slit(.6382,.6384);Block goal=new Block(10,0,0);var r=shapeRules();var targeting=new EtherwarpTargeting();
            Vec actual=START.add(new Vec(0,.05,0));
            var stale=new Aim(goal,new Vec(10,.5,.5),new Rotation(180,0),new Vec(10.5,1,.5),START.add(new Vec(0,r.eyeHeight(),0)));
            var result=targeting.revalidateAim(actual,stale,f.world(),r,()->false);
            check(result.aim()!=null,"Full execution fallback missed narrow opening");check(result.rays()>24,"Fixture failed to exercise the old execution cutoff");
            near(result.aim().sourceEye().y(),actual.y()+r.eyeHeight());
            eq(targeting.trace(result.aim().sourceEye(),result.aim().rotation().direction(),f.world(),r).block(),goal);
        });
        test("preparation accepts server Y settlement including floating point boundary and partial-block descent",()->{
            Vec upper=new Vec(-142.5,128.05,-120.5);
            Vec floor=new Vec(-142.5,128,-120.5);
            check(upper.distance(floor)>.05,"Fixture must reproduce the old strict floating-point guard failure");
            check(EtherwarpPreparationMotion.rejection(upper,floor)==null,"Normal server offset rejected");
            check(EtherwarpPreparationMotion.rejection(new Vec(-109.5,70.05+1.27,-121.5),new Vec(-109.5,69.0625+1.27,-121.5))==null,"Observed Red Blue partial-block settling rejected");
            check(EtherwarpPreparationMotion.rejection(upper,upper.add(new Vec(0,-1.05,0)))==null,"Full settlement bound rejected");
            check(EtherwarpPreparationMotion.rejection(floor,floor.add(new Vec(0,.05,0)))==null,"Small landing correction rejected");
        });
        test("preparation settlement does not admit horizontal displacement jumps long falls or unknown positions",()->{
            Vec eye=new Vec(0,70,0);
            check(EtherwarpPreparationMotion.rejection(eye,eye.add(new Vec(.051,0,0)))!=null,"Sideways displacement accepted");
            check(EtherwarpPreparationMotion.rejection(eye,eye.add(new Vec(0,.1,0)))!=null,"Upward jump/knockback accepted");
            check(EtherwarpPreparationMotion.rejection(eye,eye.add(new Vec(0,-1.06,0)))!=null,"Unbounded falling accepted");
            check(EtherwarpPreparationMotion.rejection(eye,new Vec(Double.NaN,70,0))!=null,"Unknown position accepted");
        });
        test("allowed source settlement refreshes a valid ray and still rejects an obstruction",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);var targeting=new EtherwarpTargeting();
            Vec elevated=START.add(new Vec(0,1.05,0));
            Aim prepared=targeting.findValidEtherwarpAim(elevated,goal,f.world(),RULES,()->false).aim();
            check(prepared!=null,"Initial elevated aim missing");
            Vec actual=START.add(new Vec(0,.0625,0));
            check(EtherwarpPreparationMotion.rejection(prepared.sourceEye(),actual.add(new Vec(0,RULES.eyeHeight(),0)))==null,"Settlement guard rejected fixture");
            Aim fresh=targeting.revalidateAim(actual,prepared,f.world(),RULES,()->false).aim();
            check(fresh!=null,"Settled source lost an otherwise valid target");
            eq(targeting.trace(fresh.sourceEye(),fresh.rotation().direction(),f.world(),RULES).block(),goal);
            for(int y=-2;y<10;y++)for(int z=-4;z<10;z++)f.put(new Block(5,y,z),Cell.SOLID);
            check(targeting.revalidateAim(actual,prepared,f.world(),RULES,()->false).aim()==null,"Settlement bypassed an obstructed ray");
        });
        test("unsent prepared aim is refreshed after a shared budget wait before arming confirmation",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);
            var targeting=new EtherwarpTargeting();Aim valid=aim(f,goal);
            var stale=new Aim(goal,valid.point(),new Rotation(180,0),valid.landing(),valid.sourceEye());
            var budget=new AutomationTrafficBudget();for(int i=0;i<65;i++)budget.recordWrite(150);
            var runner=new EtherwarpRunController(1500,0);runner.start(1,0,0);runner.prepared(0);
            check(!budget.acquire(4,200),"Fixture did not defer use");
            eq(runner.poll(2000),EtherwarpRunController.Action.SEND);
            Vec actual=START.add(new Vec(0,.025,0));
            check(!goal.equals(targeting.trace(actual.add(new Vec(0,RULES.eyeHeight(),0)),stale.rotation().direction(),f.world(),RULES).block()),"Fixture's old prepared direction must miss");
            Aim fresh=targeting.revalidateAim(actual,stale,f.world(),RULES,()->false).aim();
            check(fresh!=null,"A stale unsent direction must be repairable without abandoning the route");
            check(budget.acquire(4,2000),"Budget did not recover");
            eq(targeting.trace(fresh.sourceEye(),fresh.rotation().direction(),f.world(),RULES).block(),goal);
            runner.sent(fresh.landing(),2000);runner.confirm(fresh.landing(),2050);
            eq(runner.poll(2050),EtherwarpRunController.Action.FINISHED);
        });
        test("repeated waiting-eye revalidation retains a narrow witness and still rejects a new wall",()->{
            Fixture f=slit(.6382,.6384);Block goal=new Block(10,0,0);var r=shapeRules();var targeting=new EtherwarpTargeting();
            Aim pending=targeting.findValidEtherwarpAim(START,goal,f.world(),r,()->false).aim();
            check(pending!=null,"Initial narrow witness missing");
            for(int i=0;i<20;i++) {
                Vec actual=START.add(new Vec(0,(i%2)*.025,0));
                pending=targeting.revalidateAim(actual,pending,f.world(),r,()->false).aim();
                check(pending!=null,"Wait discarded the narrow witness at tick "+i);
                eq(targeting.trace(pending.sourceEye(),pending.rotation().direction(),f.world(),r).block(),goal);
            }
            for(int y=-2;y<10;y++)for(int z=-4;z<10;z++)f.put(new Block(5,y,z),Cell.SOLID);
            check(targeting.revalidateAim(START,pending,f.world(),r,()->false).aim()==null,"Aim refresh must never ignore a new obstruction");
        });
        test("chain preflight refuses an intermediate landing that can settle half a block",()->{
            Fixture f=new Fixture(180);
            f.put(new Block(0,0,0),Cell.SOLID);f.put(new Block(100,0,0),Cell.SOLID);
            var slab=new Cell(true,false,false,List.of(new Box(0,0,0,1,.5,1)),List.of(new Box(0,0,0,1,.5,1)));
            f.put(new Block(50,0,0),slab);
            check(!EtherwarpChainPolicy.stableSupport(new Block(50,0,0),f.world()),"Half-block settlement was treated as a stable prediction source");
            check(EtherwarpChainPolicy.stableSupport(new Block(100,0,0),f.world()),"Full-block chain support was rejected");
            var r=new EtherwarpRules(61,true,false,false,1.27,.6,1.8,768);
            var route=search(f.world(),new Block(100,0,0),START,r).steps();eq(route.size(),2);
            boolean rejected=false;
            try{EtherwarpChainPreflight.validate(route,0,START,f.world(),r,()->false);}catch(IllegalStateException e){rejected=e.getMessage().contains("partial-height");}
            check(rejected,"Observed door-chain failure must fall back before sending both hops");
        });
        test("chain preflight validates from each predicted landing with one server height offset",()->{
            Fixture f=new Fixture(180);for(int x:new int[]{0,50,100})f.put(new Block(x,0,0),Cell.SOLID);
            var r=new EtherwarpRules(61,true,false,false,1.27,.6,1.8,768);
            var route=search(f.world(),new Block(100,0,0),START,r).steps();eq(route.size(),2);
            var checked=EtherwarpChainPreflight.validate(route,0,START,f.world(),r,()->false);
            var targeting=new EtherwarpTargeting();
            near(checked.get(0).landing().y(),1.05);near(checked.get(1).landing().y(),1.05);
            near(checked.get(1).sourceEye().y(),checked.get(0).landing().y()+r.eyeHeight());
            for(Aim aim:checked)eq(targeting.trace(aim.sourceEye(),aim.rotation().direction(),f.world(),r).block(),aim.target());
            near(route.get(0).landing().y(),1);near(route.get(1).landing().y(),1);
            var resumed=EtherwarpChainPreflight.validate(route,1,checked.get(0).landing(),f.world(),r,()->false);
            near(resumed.get(1).sourceEye().y(),1.05+r.eyeHeight());
        });
        test("execution revalidation still rejects new obstruction unknown geometry and invalid clearance",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);var targeting=new EtherwarpTargeting();
            Aim witness=aim(f,goal);check(witness!=null,"Witness missing");
            for(int y=-2;y<10;y++)for(int z=-4;z<10;z++)f.put(new Block(5,y,z),Cell.SOLID);
            check(targeting.revalidateAim(START,witness,f.world(),RULES,()->false).aim()==null,"New wall ignored");
            for(int y=-2;y<10;y++)for(int z=-4;z<10;z++)f.put(new Block(5,y,z),Cell.UNKNOWN);
            check(targeting.revalidateAim(START,witness,f.world(),RULES,()->false).aim()==null,"Unknown wall crossed");
            f.put(goal.above(2),Cell.SOLID);
            check(targeting.revalidateAim(START,witness,f.world(),RULES,()->false).aim()==null,"Invalid landing clearance ignored");
        });
        test("chain preflight rejects cancellation without mutating route",()->{
            Fixture f=new Fixture();Block goal=new Block(10,0,0);f.put(goal,Cell.SOLID);var original=List.of(aim(f,goal));
            boolean rejected=false;try{EtherwarpChainPreflight.validate(original,0,START,f.world(),RULES,()->true);}catch(IllegalStateException expected){rejected=expected.getMessage().contains("hop 1");}
            check(rejected,"Cancelled chain was accepted");near(original.getFirst().landing().y(),1);
        });
        System.out.println("Etherwarp core: "+passed+" checks passed (including 200 randomized graph comparisons).");
    }
    private static EtherwarpRules shapeRules(){return new EtherwarpRules(61,true,true,true,1.62,.6,1.8,4096);}
    private static void putSection(EtherwarpTerrainCache cache,Block key,Cell cell){cache.put(key,new EtherwarpWorldSnapshot(new Block(key.x()*16,key.y()*16,key.z()*16),16,16,16,new short[4096],List.of(cell),0));}
    private static void putFloorSection(EtherwarpTerrainCache cache){short[] data=new short[4096];Arrays.fill(data,0,256,(short)1);cache.put(new Block(0,0,0),new EtherwarpWorldSnapshot(new Block(0,0,0),16,16,16,data,List.of(Cell.AIR,Cell.SOLID),0));}
    private static Fixture slit(double low,double high){
        Fixture f=new Fixture();f.put(new Block(10,0,0),Cell.SOLID);
        var boxes=List.of(new Box(0,0,0,.001,1,low),new Box(0,0,high,.001,1,1));
        for(int y=-2;y<8;y++)f.put(new Block(5,y,0),new Cell(true,false,true,boxes,boxes));
        return f;
    }
    private static Aim aim(Fixture f,Block goal){return new EtherwarpTargeting().findValidEtherwarpAim(START,goal,f.world(),RULES,()->false).aim();}
    private static Route search(EtherwarpWorldSnapshot world,Block goal,Vec start,EtherwarpRules rules){
        return new EtherwarpPathSearch().search(start,goal,new EtherwarpLandingValidator().validate(goal,world,rules).feet(),new SnapshotGraph(world,rules,goal),42,10000,10000,()->false,p->{});
    }
    private static void checkChain(int hops){
        Map<Block,List<Block>> edges=new HashMap<>();for(int i=0;i<hops;i++)edges.put(new Block(i,0,0),List.of(new Block(i+1,0,0)));
        eq(graphSearch(new Block(0,0,0),new Block(hops,0,0),edges,true).steps().size(),hops);
    }
    private static void checkGeometryChain(int hops){
        Fixture f=new Fixture(180);for(int i=0;i<=hops;i++)f.put(new Block(i*50,0,0),Cell.SOLID);
        var result=search(f.world(),new Block(hops*50,0,0),START,RULES);
        eq(result.steps().size(),hops);eq(result.status(),Status.ROUTE_FOUND_UNVERIFIED);
    }
    private static Route graphSearch(Block start,Block goal,Map<Block,List<Block>> edges,boolean certified){
        Graph graph=new Graph(){
            public Iterable<Block> candidates(Vec source,BooleanSupplier stop){return edges.getOrDefault(Block.at(source),List.of());}
            public Result edge(Vec source,Block target,BooleanSupplier stop){return new Result(new Aim(target,target.origin(),new Rotation(0,0),target.origin(),source),null,1);}
            public boolean certified(){return certified;}
        };
        return new EtherwarpPathSearch().search(start.origin(),goal,null,graph,1,1000,1000,()->false,p->{});
    }
    private static Graph emptyGraph(boolean certified){return new Graph(){
        public Iterable<Block> candidates(Vec source,BooleanSupplier stop){return List.of();}
        public Result edge(Vec source,Block target,BooleanSupplier stop){return new Result(null,"none",0);}
        public boolean certified(){return certified;}
    };}
    private static int oracle(Map<Block,List<Block>> edges,int n){
        int[][] adjacency=new int[n][n];for(var entry:edges.entrySet())for(Block b:entry.getValue())adjacency[entry.getKey().x()][b.x()]=1;
        int[] distance=new int[n];Arrays.fill(distance,-1);distance[0]=0;
        int[] queue=new int[n];int head=0,tail=1;queue[0]=0;
        while(head<tail){int v=queue[head++];for(int w=0;w<n;w++)if(adjacency[v][w]==1&&distance[w]<0){distance[w]=distance[v]+1;queue[tail++]=w;}}
        return distance[n-1];
    }
    private static final class Fixture {
        final Block min=new Block(-5,-3,-5);final int sx,sy=24,sz=40;
        final short[] data;final List<Cell> palette=new ArrayList<>(List.of(Cell.AIR,Cell.UNKNOWN,Cell.SOLID));
        Fixture(){this(80);}
        Fixture(int width){sx=width;data=new short[sx*sy*sz];}
        void put(Block p,Cell c){int id=palette.indexOf(c);if(id<0){id=palette.size();palette.add(c);}data[((p.y()-min.y())*sz+p.z()-min.z())*sx+p.x()-min.x()]=(short)id;}
        EtherwarpWorldSnapshot world(){return new EtherwarpWorldSnapshot(min,sx,sy,sz,data,palette,42);}
    }
    private static void test(String name,Runnable test){try{test.run();passed++;System.out.println("PASS "+name);}catch(Throwable e){throw new AssertionError("FAIL "+name,e);}}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void eq(Object actual,Object expected){check(Objects.equals(actual,expected),"Expected "+expected+", got "+actual);}
    private static void near(double a,double b){check(Math.abs(a-b)<1e-5,"Expected "+b+", got "+a);}
}

