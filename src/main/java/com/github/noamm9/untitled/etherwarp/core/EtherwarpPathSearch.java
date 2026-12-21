package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Unweighted directed BFS. Candidate order never substitutes distance for hop count. */
public final class EtherwarpPathSearch {
    public enum Status { OPTIMAL_PROVEN, ROUTE_FOUND_UNVERIFIED, SEARCH_INCOMPLETE, NO_ROUTE_PROVEN }
    public record Route(Status status,List<Aim> steps,String detail,int expanded,long rays,long revision) {
        public Route { steps=List.copyOf(steps); }
    }
    public record Progress(int expanded,int queued,long rays) {}
    public interface Graph {
        Iterable<Block> candidates(Vec source,BooleanSupplier stop);
        Result edge(Vec source,Block target,BooleanSupplier stop);
        /** True only with complete geometry, complete edge validation AND verified mechanics. */
        boolean certified();
        default double priority(Block block){return 0;}
        default double estimate(Vec feet){return 0;}
        /** Guided graphs may yield an expansion without dropping its remaining candidates. */
        default int candidateBatchSize(){return Integer.MAX_VALUE;}
        default long measuredRays(long reported){return reported;}
        default String limitations() { return ""; }
    }
    public static final class Interrupted extends RuntimeException {
        public Interrupted(String message) { super(message); }
    }
    public Route search(Vec start,Block goal,Vec goalFeet,Graph graph,long revision,long budgetMillis,
                        int maxNodes,BooleanSupplier cancelled,Consumer<Progress> progress) {
        return searchOrdered(start,goal,goalFeet,graph,revision,budgetMillis,maxNodes,cancelled,progress,false);
    }
    /** Goal-directed ordering trades minimum-hop proof for lower latency. Every returned edge is still validated. */
    public Route searchGuided(Vec start,Block goal,Vec goalFeet,Graph graph,long revision,long budgetMillis,
                              int maxNodes,BooleanSupplier cancelled,Consumer<Progress> progress) {
        return searchOrdered(start,goal,goalFeet,graph,revision,budgetMillis,maxNodes,cancelled,progress,true);
    }
    private Route searchOrdered(Vec start,Block goal,Vec goalFeet,Graph graph,long revision,long budgetMillis,
                                int maxNodes,BooleanSupplier cancelled,Consumer<Progress> progress,boolean guided) {
        long deadline=System.nanoTime()+budgetMillis*1_000_000L;
        BooleanSupplier stop=()->cancelled.getAsBoolean()||System.nanoTime()>=deadline;
        if(goalFeet!=null&&start.distance(goalFeet)<.05)
            return new Route(Status.OPTIMAL_PROVEN,List.of(),"Already at destination; zero teleports",0,0,revision);
        record Node(Vec feet,Block block,int depth,long sequence,Iterator<Block> remaining,double deferred) {}
        var queue=new PriorityQueue<Node>(Comparator.<Node>comparingDouble(n->n.depth+(guided?graph.estimate(n.feet):0)+n.deferred)
            .thenComparing(Comparator.<Node>comparingDouble(n->n.block()==null?0:graph.priority(n.block())).reversed())
            .thenComparingLong(Node::sequence));
        long sequence=0;queue.add(new Node(start,null,0,sequence++,null,0));
        var visited=new HashSet<Block>();var parent=new HashMap<Block,Block>();var instructions=new HashMap<Block,Aim>();
        int expanded=0;long rays=0;
        try {
            while(!queue.isEmpty()) {
                if(stop.getAsBoolean()) throw new Interrupted(cancelled.getAsBoolean()?"Cancelled":"Time budget reached");
                Node current=queue.remove();
                Iterator<Block> candidates=current.remaining;
                if(candidates==null){expanded++;candidates=graph.candidates(current.feet,stop).iterator();}
                int batch=guided?Math.max(1,graph.candidateBatchSize()):Integer.MAX_VALUE,processed=0;
                while(processed<batch && candidates.hasNext()) {
                    Block next=candidates.next();processed++;
                    if(stop.getAsBoolean()) throw new Interrupted(cancelled.getAsBoolean()?"Cancelled":"Time budget reached");
                    if(visited.contains(next)) continue;
                    Result edge=graph.edge(current.feet,next,stop);rays+=edge.rays();
                    if(stop.getAsBoolean()) throw new Interrupted(cancelled.getAsBoolean()?"Cancelled":"Time budget reached");
                    if(edge.aim()==null) continue;
                    visited.add(next);parent.put(next,current.block);instructions.put(next,edge.aim());
                    if(next.equals(goal)) {
                        var steps=new ArrayList<Aim>();Block cursor=next;
                        while(cursor!=null) {steps.add(instructions.get(cursor));cursor=parent.get(cursor);}
                        Collections.reverse(steps);
                        return new Route(graph.certified()&&!guided?Status.OPTIMAL_PROVEN:Status.ROUTE_FOUND_UNVERIFIED,
                            steps,graph.limitations(),expanded,graph.measuredRays(rays),revision);
                    }
                    if(visited.size()>=maxNodes) throw new Interrupted("Node/memory budget reached");
                    queue.add(new Node(edge.aim().landing(),next,current.depth+1,sequence++,null,0));
                }
                if(candidates.hasNext())queue.add(new Node(current.feet,current.block,current.depth,
                    sequence++,candidates,current.deferred+1));
                progress.accept(new Progress(expanded,queue.size(),rays));
            }
            return new Route(graph.certified()?Status.NO_ROUTE_PROVEN:Status.SEARCH_INCOMPLETE,List.of(),
                "No route found. "+graph.limitations(),expanded,graph.measuredRays(rays),revision);
        } catch(Interrupted interrupted) {
            return new Route(Status.SEARCH_INCOMPLETE,List.of(),interrupted.getMessage()+". "+graph.limitations(),expanded,graph.measuredRays(rays),revision);
        }
    }

    /** Chunk buckets are discovered on demand; only compact valid landing coordinates are retained. */
    public static final class SnapshotGraph implements Graph {
        private final EtherwarpWorldSnapshot world;
        private final EtherwarpRules rules;
        private final Block goal;
        private final int landingLimit;
        private int indexedLandings;
        private final EtherwarpTargeting targeting=new EtherwarpTargeting();
        private final EtherwarpLandingValidator validator=new EtherwarpLandingValidator();
        private final Map<Long,List<Block>> buckets=new HashMap<>();
        private final Map<EdgeKey,Result> cache=new LinkedHashMap<>(128,.75f,true) {
            @Override protected boolean removeEldestEntry(Map.Entry<EdgeKey,Result> e) { return size()>2048; }
        };
        private record EdgeKey(Vec feet,Block target) {}
        public SnapshotGraph(EtherwarpWorldSnapshot world,EtherwarpRules rules,Block goal) {this(world,rules,goal,200_000);}
        public SnapshotGraph(EtherwarpWorldSnapshot world,EtherwarpRules rules,Block goal,int landingLimit) {
            this.world=world;this.rules=rules;this.goal=goal;this.landingLimit=landingLimit;
        }
        @Override public Iterable<Block> candidates(Vec source,BooleanSupplier stop) {
            // Test the direct goal edge before spending any time indexing intermediate landings.
            return ()->new Iterator<>() {
                boolean goalPending=true;
                Iterator<Block> remaining;
                private Iterator<Block> remaining(){if(remaining==null)remaining=discover(source,stop).iterator();return remaining;}
                public boolean hasNext(){return goalPending||remaining().hasNext();}
                public Block next(){if(goalPending){goalPending=false;return goal;}return remaining().next();}
            };
        }
        private List<Block> discover(Vec source,BooleanSupplier stop) {
            var result=new ArrayList<Block>();
            int radius=(int)Math.ceil(rules.range()+1);
            int minX=Math.max(world.min.x(),(int)Math.floor(source.x())-radius),maxX=Math.min(world.min.x()+world.sizeX-1,(int)Math.floor(source.x())+radius);
            int minZ=Math.max(world.min.z(),(int)Math.floor(source.z())-radius),maxZ=Math.min(world.min.z()+world.sizeZ-1,(int)Math.floor(source.z())+radius);
            for(int cx=Math.floorDiv(minX,16);cx<=Math.floorDiv(maxX,16);cx++) for(int cz=Math.floorDiv(minZ,16);cz<=Math.floorDiv(maxZ,16);cz++) {
                long key=((long)cx<<32)^(cz&0xffffffffL);
                List<Block> bucket=buckets.get(key);
                if(bucket==null) {
                    var list=new ArrayList<Block>();
                    for(int y=world.min.y();y<world.min.y()+world.sizeY-2;y++) {
                        if(stop.getAsBoolean()) throw new Interrupted("Interrupted during landing discovery");
                        for(int z=Math.max(world.min.z(),cz*16);z<Math.min(world.min.z()+world.sizeZ,cz*16+16);z++)
                            for(int x=Math.max(world.min.x(),cx*16);x<Math.min(world.min.x()+world.sizeX,cx*16+16);x++) {
                                Block p=new Block(x,y,z);
                                if(!world.get(p).passable()&&validator.validate(p,world,rules).valid()) {
                                    if(++indexedLandings>landingLimit) throw new Interrupted("Landing index memory budget reached");
                                    list.add(p);
                                }
                            }
                    }
                    bucket=List.copyOf(list);buckets.put(key,bucket);
                }
                for(Block p:bucket) {
                    double dx=Math.max(0,Math.abs(p.x()+.5-source.x())-.5), dz=Math.max(0,Math.abs(p.z()+.5-source.z())-.5);
                    double ey=source.y()+rules.eyeHeight(),dy=Math.max(p.y()-ey,Math.max(0,ey-p.y()-1));
                    if(dx*dx+dy*dy+dz*dz<=rules.range()*rules.range()+1e-7&&!p.equals(goal)) result.add(p);
                }
            }
            // Order within a BFS layer only; every retained candidate is still considered.
            // This changes neither edge cost nor FIFO layer ordering.
            result.sort(Comparator.comparingDouble(p->{double dx=(double)p.x()-goal.x(),dy=(double)p.y()-goal.y(),dz=(double)p.z()-goal.z();return dx*dx+dy*dy+dz*dz;}));
            return result;
        }
        @Override public Result edge(Vec source,Block target,BooleanSupplier stop) {
            EdgeKey key=new EdgeKey(source,target);Result cached=cache.get(key);if(cached!=null) return new Result(cached.aim(),cached.reason(),0);
            Result found=targeting.findValidEtherwarpAim(source,target,world,rules,stop);
            if(!stop.getAsBoolean()) cache.put(key,found);
            return found;
        }
        @Override public boolean certified(){return false;}
        @Override public String limitations(){return "Bounded/possibly partial world; finite visibility sampling; Hypixel mechanics unverified";}
    }
}

