package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Bounded speculative window. Predicted completion is never reported as confirmed completion. */
public final class EtherwarpPredictionQueue {
    public record Pending(int step,Vec landing,long sentAt){}
    private final int capacity;
    private final ArrayDeque<Pending> pending=new ArrayDeque<>();
    private final Set<Integer> acknowledgedIds=new HashSet<>();
    private int next,confirmed,total;
    private String failure="";
    public EtherwarpPredictionQueue(int capacity){if(capacity<1||capacity>16)throw new IllegalArgumentException();this.capacity=capacity;}
    public void start(int total,int first){if(first<0||total<=first)throw new IllegalArgumentException();pending.clear();acknowledgedIds.clear();next=confirmed=first;this.total=total;failure="";}
    public boolean canSend(){return failure.isEmpty()&&next<total&&pending.size()<capacity;}
    public void enqueue(Vec landing,long now){if(!canSend())throw new IllegalStateException("Prediction window full or stopped");pending.addLast(new Pending(next++,landing,now));}
    public boolean confirm(int teleportId,Vec actual){
        if(acknowledgedIds.contains(teleportId))return true;
        var expected=pending.peekFirst();if(expected==null)return false;
        if(actual.distance(expected.landing())>.45){failure="Server prediction mismatch; stopped and resynchronized";pending.clear();return false;}
        acknowledgedIds.add(teleportId);pending.removeFirst();confirmed=expected.step()+1;return true;
    }
    public void expire(long now){if(!pending.isEmpty()&&now-pending.getFirst().sentAt()>=3000){failure="Prediction confirmation timed out; no retry";pending.clear();}}
    public void stop(){failure="Stopped";pending.clear();}
    public int next(){return next;}
    public int confirmed(){return confirmed;}
    public int pending(){return pending.size();}
    public boolean complete(){return failure.isEmpty()&&confirmed==total&&pending.isEmpty();}
    public String failure(){return failure;}
    public Vec predicted(){return pending.isEmpty()?null:pending.getLast().landing();}
}
