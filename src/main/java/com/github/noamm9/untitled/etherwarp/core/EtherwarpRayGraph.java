package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Approximate outgoing-edge discovery: one first-hit ray discovers a target, not thousands per hidden block. */
public final class EtherwarpRayGraph implements EtherwarpPathSearch.Graph {
    private final EtherwarpWorldSnapshot world;
    private final EtherwarpRules rules;
    private final Block goal;
    private final List<Vec> hints;
    private final int samples;
    private Map<Block,Double> priorities=Map.of();
    public EtherwarpRayGraph prioritize(Map<Block,Double> scores){priorities=Map.copyOf(scores);return this;}
    @Override public double priority(Block block){return priorities.getOrDefault(block,0.0);}
    public Set<Block> outgoing(Vec source,BooleanSupplier stop){return new LinkedHashSet<>(discover(source,stop));}
    private final EtherwarpTargeting targeting=new EtherwarpTargeting();
    private final EtherwarpLandingValidator validator=new EtherwarpLandingValidator();
    private record Neighbors(Map<Block,Aim> aims,long rays) {}
    private final Map<Vec,Neighbors> cache=new LinkedHashMap<>(16,.75f,true) {
        protected boolean removeEldestEntry(Map.Entry<Vec,Neighbors> entry){return size()>128;}
    };
    private long pendingRays,totalRays,unloadedRays,boundaryRays;
    public EtherwarpRayGraph(EtherwarpWorldSnapshot world,EtherwarpRules rules,Block goal,List<Vec> hints,int samples) {
        if(samples<1||samples>16384)throw new IllegalArgumentException("Invalid outward sample count");
        this.world=world;this.rules=rules;this.goal=goal;this.hints=List.copyOf(hints);this.samples=samples;
    }
    public long totalRays(){return totalRays;}
    public long measuredRays(long reported){return totalRays;}
    public Iterable<Block> candidates(Vec source,BooleanSupplier stop) {
        // Keep direct-goal testing lazy: do not generate the sphere if the goal is already visible.
        return ()->new Iterator<>() {
            boolean first=true;Iterator<Block> rest;
            private Iterator<Block> rest(){if(rest==null)rest=discover(source,stop).iterator();return rest;}
            public boolean hasNext(){return first||rest().hasNext();}
            public Block next(){if(first){first=false;return goal;}return rest().next();}
        };
    }
    private List<Block> discover(Vec source,BooleanSupplier stop) {
        Neighbors existing=cache.get(source);
        Map<Block,Aim> found;
        if(existing!=null)found=existing.aims();
        else {
            found=new HashMap<>();Vec eye=source.add(new Vec(0,rules.eyeHeight(),0));long before=totalRays;
            for(Vec hint:hints){check(stop);Vec delta=hint.sub(eye);if(delta.length()>1e-8)cast(eye,Geometry.aim(eye,hint),found);}
            // Uniform sphere covers diagonal, vertical and ceiling routes without assuming room doors are mandatory.
            double golden=Math.PI*(3-Math.sqrt(5));
            for(int i=0;i<samples;i++) {
                check(stop);double y=1-2*(i+.5)/samples,r=Math.sqrt(Math.max(0,1-y*y)),theta=i*golden;
                Vec direction=new Vec(Math.cos(theta)*r,y,Math.sin(theta)*r);
                cast(eye,Geometry.aim(eye,eye.add(direction)),found);
            }
            // Extra shallow downward rays efficiently cover walkable floors in long corridors.
            for(int pitch:new int[]{3,8,15,30,60,-15,-60})for(int yaw=-180;yaw<180;yaw+=6){check(stop);cast(eye,new Rotation(yaw,pitch),found);}
            cache.put(source,new Neighbors(Map.copyOf(found),totalRays-before));
        }
        var ordered=new ArrayList<>(found.keySet());ordered.remove(goal);
        ordered.sort(Comparator.<Block>comparingDouble(this::priority).reversed().thenComparingDouble(p->p.origin().distance(goal.origin()))
            .thenComparingInt(Block::x).thenComparingInt(Block::y).thenComparingInt(Block::z));
        return ordered;
    }
    private void check(BooleanSupplier stop){if(stop.getAsBoolean())throw new EtherwarpPathSearch.Interrupted("Ray discovery interrupted");}
    private void cast(Vec eye,Rotation rotation,Map<Block,Aim> found) {
        totalRays++;pendingRays++;
        Hit hit=targeting.trace(eye,rotation.direction(),world,rules);
        if(hit.unknown()) {if(world.contains(hit.block()))unloadedRays++;else boundaryRays++;return;}
        if(hit.block()==null||found.containsKey(hit.block()))return;
        var landing=validator.validate(hit.block(),world,rules);
        if(landing.valid())found.put(hit.block(),new Aim(hit.block(),hit.point(),rotation,landing.feet(),eye));
    }
    public Result edge(Vec source,Block target,BooleanSupplier stop) {
        Neighbors neighbors=cache.get(source);
        Aim witness=neighbors==null?null:neighbors.aims().get(target);
        long discoveryRays=pendingRays;pendingRays=0;
        if(witness!=null)return new Result(witness,null,(int)discoveryRays);
        // Detailed fallback is limited to the actual goal, never every hidden landing block.
        if(!target.equals(goal))return new Result(null,"No sampled witness",(int)discoveryRays);
        Result result=targeting.findValidEtherwarpAim(source,target,world,rules,stop);
        totalRays+=result.rays();
        return new Result(result.aim(),result.reason(),(int)discoveryRays+result.rays());
    }
    public boolean certified(){return false;}
    public String limitations(){return "Sampled graph (not proof of impossibility); "+unloadedRays+" unloaded-ray encounters, "+boundaryRays+" snapshot-boundary encounters; Hypixel mechanics unverified";}
}
