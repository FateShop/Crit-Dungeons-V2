package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Small room-corridor graph. Every edge has a ray witness; misses can refine this corridor without searching unrelated dungeon branches. */
public final class EtherwarpPortalPlanner {
    public record Tile(int x,int z) {}
    public record Room(String id,List<Tile> tiles,Integer roof) {public Room{tiles=List.copyOf(tiles);}}
    public record Door(String a,String b,int x,int z,boolean alongX) {}
    public record Layout(List<Room> rooms,List<Door> doors) {public Layout{rooms=List.copyOf(rooms);doors=List.copyOf(doors);}}
    public record Attempt(EtherwarpPathSearch.Route route,int rooms,int waypoints,long preparationNanos,String outcome) {}
    public static List<String> corridor(String start,String goal,Layout layout) {
        if(start==null||goal==null)return List.of();
        var parent=new HashMap<String,String>();var queue=new ArrayDeque<String>();parent.put(start,null);queue.add(start);
        while(!queue.isEmpty()) {
            String here=queue.remove();if(here.equals(goal)) {
                var path=new ArrayList<String>();for(String p=goal;p!=null;p=parent.get(p))path.add(p);
                Collections.reverse(path);return List.copyOf(path);
            }
            for(var door:layout.doors()) {
                String next=door.a().equals(here)?door.b():door.b().equals(here)?door.a():null;
                if(next!=null&&!parent.containsKey(next)){parent.put(next,here);queue.add(next);}
            }
        }
        return List.of();
    }
    private static boolean contains(Room room,double x,double z) {
        for(var tile:room.tiles())if(x>=tile.x()-15&&x<tile.x()+16&&z>=tile.z()-15&&z<tile.z()+16)return true;
        return false;
    }
    private static String roomAt(Layout layout,Vec feet) {
        for(var room:layout.rooms())if(contains(room,feet.x(),feet.z()))return room.id();
        for(var door:layout.doors())if(Math.abs(feet.x()-door.x()-.5)<=1.5&&Math.abs(feet.z()-door.z()-.5)<=1.5)
            return (door.alongX()?feet.x()<door.x()+.5:feet.z()<door.z()+.5)?door.a():door.b();
        // The one-block strips joining sections of one large room are not separate doors.
        for(var room:layout.rooms())for(var tile:room.tiles())
            if(feet.x()>=tile.x()-16&&feet.x()<tile.x()+17&&feet.z()>=tile.z()-16&&feet.z()<tile.z()+17)return room.id();
        return null;
    }
    public static Attempt plan(Vec start,Block goal,EtherwarpWorldSnapshot world,EtherwarpRules rules,Layout layout,
                               Map<Block,Double> scores,long budgetMillis,int maxNodes,BooleanSupplier cancelled) {
        return plan(start,goal,world,rules,layout,scores,budgetMillis,maxNodes,cancelled,false);
    }
    public static Attempt plan(Vec start,Block goal,EtherwarpWorldSnapshot world,EtherwarpRules rules,Layout layout,
                               Map<Block,Double> scores,long budgetMillis,int maxNodes,BooleanSupplier cancelled,boolean refine) {
        return plan(start,goal,world,rules,layout,scores,budgetMillis,maxNodes,cancelled,refine,false);
    }
    public static Attempt plan(Vec start,Block goal,EtherwarpWorldSnapshot world,EtherwarpRules rules,Layout layout,
                               Map<Block,Double> scores,long budgetMillis,int maxNodes,BooleanSupplier cancelled,boolean refine,boolean discover) {
        long began=System.nanoTime(),deadline=began+budgetMillis*1_000_000;
        BooleanSupplier stop=()->cancelled.getAsBoolean()||System.nanoTime()>=deadline;
        var sequence=corridor(roomAt(layout,start),roomAt(layout,goal.origin()),layout);
        if(sequence.isEmpty())return null;
        var selected=layout.rooms().stream().filter(r->sequence.contains(r.id())).toList();
        var nodes=new LinkedHashSet<Block>();nodes.add(goal);
        var validator=new EtherwarpLandingValidator();
        record Column(int x,int z,Integer roof) {}
        var columns=new LinkedHashSet<Column>();
        for(var room:selected) {
            for(var tile:room.tiles())for(int dx:(refine?new int[]{-14,-10,-5,0,5,10,14}:new int[]{-10,0,10}))for(int dz:(refine?new int[]{-14,-10,-5,0,5,10,14}:new int[]{-10,0,10}))
                columns.add(new Column(tile.x()+dx,tile.z()+dz,room.roof()));
            // Spread scored hubs across the room instead of selecting a cluster of adjacent floor blocks.
            var buckets=new HashSet<Block>();int kept=0;
            var ranked=scores.entrySet().stream().filter(e->contains(room,e.getKey().x()+.5,e.getKey().z()+.5))
                .sorted(Map.Entry.<Block,Double>comparingByValue().reversed()).toList();
            for(var entry:ranked) {
                if(stop.getAsBoolean())return incomplete(sequence.size(),nodes.size(),began,world.revision,cancelled.getAsBoolean());
                Block b=entry.getKey(),bucket=new Block(Math.floorDiv(b.x(),8),Math.floorDiv(b.y(),4),Math.floorDiv(b.z(),8));
                if(buckets.add(bucket)&&validator.validate(b,world,rules).valid()){nodes.add(b);if(++kept>=(refine?24:12))break;}
            }
        }
        for(var door:layout.doors())if(sequence.contains(door.a())&&sequence.contains(door.b())) {
            // Land on either side of a doorway, never assume the doorway itself is a standable block.
            for(int along:(refine?new int[]{-6,-5,-4,-3,-2,-1,1,2,3,4,5,6}:new int[]{-5,-3,-2,-1,1,2,3,5}))for(int across:(refine?new int[]{-2,-1,0,1,2}:new int[]{-1,0,1})) {
                int x=door.x()+(door.alongX()?along:across),z=door.z()+(door.alongX()?across:along);
                Integer roof=selected.stream().filter(r->contains(r,x+.5,z+.5)).map(Room::roof).filter(Objects::nonNull).findFirst().orElse(null);
                columns.add(new Column(x,z,roof));
            }
        }
        for(var column:columns) {
            var candidates=new ArrayList<Block>();
            int top=Math.min(world.min.y()+world.sizeY-3,column.roof()==null?(int)Math.max(start.y(),goal.y())+24:column.roof()-3);
            for(int y=world.min.y();y<=top;y++) {
                if(stop.getAsBoolean())return incomplete(sequence.size(),nodes.size(),began,world.revision,cancelled.getAsBoolean());
                Block b=new Block(column.x(),y,column.z());
                if(!world.get(b).collision().isEmpty()&&validator.validate(b,world,rules).valid())candidates.add(b);
            }
            candidates.sort(Comparator.comparingDouble(b->Math.min(Math.abs(b.y()+1-start.y()),Math.abs(b.y()-goal.y()))));
            // Keep distinct floors; do not fill the graph with several neighboring slab heights.
            var levels=new ArrayList<Integer>();
            for(Block b:candidates)if(levels.stream().noneMatch(y->Math.abs(y-b.y())<3)) {
                nodes.add(b);levels.add(b.y());if(levels.size()>=3)break;
            }
        }
        long prepared=System.nanoTime()-began;
        var quick=new EtherwarpRules(rules.range(),rules.includeHalfBlocks(),rules.shapeTargeting(),rules.surfaceLanding(),
            rules.eyeHeight(),rules.playerWidth(),rules.playerHeight(),Math.min(refine?48:24,rules.visibilityBudget()));
        var targeting=new EtherwarpTargeting();
        // Keep the complete bounded room grid. Selecting only the 24 closest-to-goal nodes
        // discards the waypoints behind/alongside the player that are necessary for detours.
        // A dense grid can still miss the off-grid witness around a narrow corner. Only the
        // bounded refinement stage discovers ray witnesses; the fast grid stage stays unchanged.
        var adaptive=refine&&(nodes.size()<24||discover)?new EtherwarpRayGraph(world,rules,goal,nodes.stream()
            .map(b->b.origin().add(new Vec(.5,.95,.5))).toList(),256):null;

        var graph=new EtherwarpPathSearch.Graph() {
            long rays;
            public int candidateBatchSize(){return 8;}
            public Iterable<Block> candidates(Vec feet,BooleanSupplier ignored) {
                var list=new ArrayList<>(nodes);list.remove(goal);
                Vec eye=feet.add(new Vec(0,rules.eyeHeight(),0));
                list.removeIf(b->eye.distance(b.origin().add(new Vec(.5,.5,.5)))>rules.range()+.87);
                list.sort(Comparator.<Block>comparingDouble(b->estimate(b.origin()))
                    .thenComparingDouble(b->b.origin().distance(goal.origin()))
                    .thenComparing(Comparator.<Block>comparingDouble(b->scores.getOrDefault(b,0.0)).reversed()));
                if(adaptive!=null) {
                    var witnessed=new LinkedHashSet<Block>();
                    int kept=0;
                    for(Block b:adaptive.outgoing(feet,stop)) {
                        String mappedRoom=roomAt(layout,b.origin());
                        if(mappedRoom!=null&&sequence.contains(mappedRoom)&&!b.equals(goal)&&witnessed.add(b)&&++kept>=64)break;
                    }
                    // Positive ray witnesses are cheaper and more useful than untested grid misses.
                    witnessed.addAll(list);list=new ArrayList<>(witnessed);
                }
                list.addFirst(goal);return list;
            }
            public Result edge(Vec feet,Block target,BooleanSupplier ignored) {
                if(adaptive!=null&&!target.equals(goal)) {
                    var witness=adaptive.edge(feet,target,stop);
                    if(witness.aim()!=null)return new Result(witness.aim(),null,0);
                }
                var result=targeting.findValidEtherwarpAim(feet,target,world,quick,stop);rays+=result.rays();
                // Detailed targeting remains available at the destination, including narrow visible openings.
                if(result.aim()==null&&target.equals(goal)&&!stop.getAsBoolean()&&quick.visibilityBudget()<rules.visibilityBudget()) {
                    // A blocked goal is tested from many nodes: spending thousands of rays on
                    // each miss starves exploration of the detour itself.
                    var bounded=new EtherwarpRules(rules.range(),rules.includeHalfBlocks(),rules.shapeTargeting(),rules.surfaceLanding(),
                        rules.eyeHeight(),rules.playerWidth(),rules.playerHeight(),Math.min(refine?128:64,rules.visibilityBudget()));
                    var detailed=targeting.findValidEtherwarpAim(feet,target,world,bounded,stop);rays+=detailed.rays();return detailed;
                }
                return result;
            }
            public boolean certified(){return false;}
            public double priority(Block b){return scores.getOrDefault(b,0.0);}
            public double estimate(Vec feet) {
                String room=roomAt(layout,feet);int index=room==null?-1:sequence.indexOf(room);
                double roomsLeft=index<0?sequence.size():sequence.size()-1-index;
                Vec localGoal=goal.origin();
                if(index>=0&&index+1<sequence.size())for(var door:layout.doors())
                    if((door.a().equals(sequence.get(index))&&door.b().equals(sequence.get(index+1)))||
                       (door.b().equals(sequence.get(index))&&door.a().equals(sequence.get(index+1)))) {
                        localGoal=new Vec(door.x()+.5,feet.y(),door.z()+.5);break;
                    }
                return roomsLeft*3+feet.distance(localGoal)/16;
            }
            public long measuredRays(long ignored){return rays+(adaptive==null?0:adaptive.totalRays());}
            public String limitations(){return "Room-corridor waypoint graph; finite visibility; Hypixel mechanics unverified";}
        };
        long remaining=Math.max(1,(deadline-System.nanoTime())/1_000_000);
        var landing=validator.validate(goal,world,rules);
        var result=new EtherwarpPathSearch().searchGuided(start,goal,landing.feet(),graph,world.revision,remaining,maxNodes,cancelled,p->{});
        String outcome=cancelled.getAsBoolean()?"CANCELED":!result.steps().isEmpty()||result.status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN?"FOUND":
            result.detail().contains("Node/memory")?"NODE_BUDGET":
            System.nanoTime()>=deadline||result.detail().contains("Time budget")?"BUDGET":"WAYPOINTS_EXHAUSTED";
        return new Attempt(result,sequence.size(),nodes.size(),prepared,outcome);
    }
    private static Attempt incomplete(int rooms,int nodes,long began,long revision,boolean canceled) {
        return new Attempt(new EtherwarpPathSearch.Route(EtherwarpPathSearch.Status.SEARCH_INCOMPLETE,List.of(),
            "Room waypoint preparation budget reached",0,0,revision),rooms,nodes,System.nanoTime()-began,canceled?"CANCELED":"PREPARATION_BUDGET");
    }
}
