package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;

/** Counts only packet class names, never payloads. All access is synchronized across network/client threads. */
public final class PacketTrafficMeter {
    private final NavigableMap<Long,Map<String,Long>> recent=new TreeMap<>();
    private final Map<String,Long> run=new TreeMap<>(),after=new TreeMap<>();
    private Map<String,Long> baseline=Map.of();
    private long started=-1,stopped=-1;
    private String mode="none";
    public synchronized void record(String type,long now){
        long bucket=Math.floorDiv(now,100);
        recent.computeIfAbsent(bucket,k->new TreeMap<>()).merge(type,1L,Long::sum);
        recent.headMap(bucket-200,false).clear();
        if(started>=0&&stopped<0)run.merge(type,1L,Long::sum);
        else if(stopped>=0&&now<=stopped+10000)after.merge(type,1L,Long::sum);
    }
    public synchronized void begin(String mode,long now){
        baseline=window(now-5000,now);run.clear();after.clear();started=now;stopped=-1;this.mode=mode;
    }
    public synchronized void end(long now){if(started>=0&&stopped<0)stopped=now;}
    /** A new controller inside the post-run window continues the same incident history. */
    public synchronized void resume(){
        if(started<0||stopped<0)return;
        after.forEach((key,value)->run.merge(key,value,Long::sum));after.clear();stopped=-1;
    }
    private Map<String,Long> window(long start,long end){
        var result=new TreeMap<String,Long>();
        for(var bucket:recent.subMap(Math.floorDiv(start,100),true,Math.floorDiv(end,100),true).values())
            bucket.forEach((key,value)->result.merge(key,value,Long::sum));
        return result;
    }
    public synchronized boolean monitoring(long now){return started>=0&&(stopped<0||now<=stopped+10000);}
    public synchronized boolean complete(long now){return stopped>=0&&now>stopped+10000;}
    public synchronized Map<String,Long> baseline(){return Map.copyOf(baseline);}
    public synchronized Map<String,Long> run(){return Map.copyOf(run);}
    public synchronized Map<String,Long> after(){return Map.copyOf(after);}
    public synchronized String summary(long now){
        long peak=recent.values().stream().mapToLong(b->b.values().stream().mapToLong(Long::longValue).sum()).max().orElse(0);
        return "mode="+mode+" run_ms="+(started<0?0:Math.max(0,(stopped<0?now:stopped)-started))+" peak_packets_per_100ms="+peak+
            " baseline_5s="+baseline+" run="+run+" after="+after+" last_1s="+window(now-1000,now);
    }
}
