package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** A recovery waypoint is usable only with TWO validated legs, never just a nearby landing. */
public final class EtherwarpDetourPlanner {
    public static final int MAX_ATTEMPTS=10;
    public static boolean canRecover(Vec sent,Vec actual,int attempts) {
        return sent!=null&&actual!=null&&attempts>=0&&attempts<MAX_ATTEMPTS&&Double.isFinite(sent.distance(actual))&&sent.distance(actual)<=.35;
    }
    public record Detour(Block via,List<EtherwarpTargeting.Aim> steps) {}
    public static Detour find(Vec source,Block goal,EtherwarpWorldSnapshot world,EtherwarpRules rules,
                              Set<Block> tried,Predicate<Block> allowed,BooleanSupplier canceled) {
        var targeting=new EtherwarpTargeting();var validator=new EtherwarpLandingValidator();
        if(tried.size()>=MAX_ATTEMPTS)return null;
        long deadline=System.nanoTime()+250_000_000L;
        BooleanSupplier stop=()->canceled.getAsBoolean()||System.nanoTime()>=deadline;
        var quick=new EtherwarpRules(rules.range(),rules.includeHalfBlocks(),false,false,rules.eyeHeight(),rules.playerWidth(),rules.playerHeight(),64);
        if(!validator.validate(goal,world,quick).valid())return null;
        var seen=new HashSet<Block>();
        for(int radius:new int[]{2,3,4,6,8,10})for(int angle=0;angle<16;angle++)for(int dy:new int[]{-1,0,-2,1,-3,2}) {
            if(stop.getAsBoolean())return null;
            double theta=angle*Math.PI/8;
            Block b=new Block((int)Math.floor(source.x()+Math.cos(theta)*radius),(int)Math.floor(source.y())+dy,
                (int)Math.floor(source.z()+Math.sin(theta)*radius));
            if(b.equals(goal)||tried.contains(b)||!seen.add(b)||!allowed.test(b))continue;
            var landing=validator.validate(b,world,quick);
            if(!landing.valid()||landing.feet().distance(source)<1)continue;
            var first=targeting.findValidEtherwarpAim(source,b,world,quick,stop).aim();
            if(first==null)continue;
            var onward=targeting.findValidEtherwarpAim(first.landing(),goal,world,quick,stop).aim();
            if(onward!=null)return new Detour(b,List.of(first,onward));
        }
        return null;
    }
}
