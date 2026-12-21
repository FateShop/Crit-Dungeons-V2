package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;

/** Local headroom policy, not a claim about a server's private rate limit. Never filters a packet. */
public final class AutomationTrafficBudget {
    // Addon-only rolling second; all traffic still contributes to the short burst window.
    // These are local safety targets, not published or experimentally established Hypixel limits.
    private static final int PER_100MS=5;
    private static final int PER_SECOND=50;
    public static boolean healthUrgent(double health,double maximum) {
        return Double.isFinite(health)&&Double.isFinite(maximum)&&health>0&&maximum>0&&health/maximum<.5;
    }
    public static boolean menuTransitionReady(long now,long lastTeleport) {
        return lastTeleport==Long.MIN_VALUE || now>=lastTeleport&&now-lastTeleport>=50;
    }
    private record Reservation(long time,int cost) {}
    private final ArrayDeque<Long> writes=new ArrayDeque<>();
    private final ArrayDeque<Long> addonWrites=new ArrayDeque<>();
    private final ArrayDeque<Reservation> reservations=new ArrayDeque<>();
    private final IdentityHashMap<Object,ArrayDeque<Boolean>> queued=new IdentityHashMap<>();
    private int pendingPackets,pendingAddon;
    public synchronized void recordQueued(Object packet){enqueue(packet,true);}
    private void enqueue(Object packet,boolean addon) {
        queued.computeIfAbsent(packet,k->new ArrayDeque<>()).addLast(addon);
        pendingPackets++;if(addon)pendingAddon++;
    }
    public synchronized void recordQueued(Object packet,long now,boolean automation) {
        prune(now);
        // Transfer allowance to the real queued packet, rather than counting it twice for 250ms.
        if(automation&&!reservations.isEmpty()) {
            Reservation first=reservations.removeFirst();
            if(first.cost()>1)reservations.addFirst(new Reservation(first.time(),first.cost()-1));
        }
        enqueue(packet,automation);
    }
    public synchronized void recordWrite(Object packet,long now){
        recordWrite(packet,now,true);
    }
    public synchronized void recordWrite(Object packet,long now,boolean addon){
        var flags=queued.get(packet);
        if(flags!=null) {
            addon=flags.removeFirst();if(flags.isEmpty())queued.remove(packet);
            pendingPackets--;if(addon)pendingAddon--;
        }
        recordWrite(now,addon);
    }
    public synchronized void reset(){queued.clear();pendingPackets=0;pendingAddon=0;writes.clear();addonWrites.clear();reservations.clear();}
    public synchronized void recordWrite(long now){recordWrite(now,true);}
    public synchronized void recordWrite(long now,boolean addon){prune(now);writes.addLast(now);if(addon)addonWrites.addLast(now);}
    private void prune(long now) {
        while(!writes.isEmpty()&&now-writes.peekFirst()>=1000)writes.removeFirst();
        while(!addonWrites.isEmpty()&&now-addonWrites.peekFirst()>=1000)addonWrites.removeFirst();
        while(!reservations.isEmpty()&&now-reservations.peekFirst().time()>=250)reservations.removeFirst();
    }
    public synchronized boolean acquire(int cost,long now) {
        return acquire(cost,now,false);
    }
    public synchronized boolean acquire(int cost,long now,boolean urgent) {
        return acquire(cost,now,urgent,0);
    }
    /** Admission headroom anticipates protocol responses that cannot be filtered after a use. */
    public synchronized boolean acquire(int cost,long now,boolean urgent,int headroom) {
        if(cost<1||cost>9)throw new IllegalArgumentException("Invalid action cost");
        if(headroom<0||headroom>=PER_SECOND)throw new IllegalArgumentException("Invalid response headroom");
        prune(now);
        int reserved=reservations.stream().mapToInt(Reservation::cost).sum();
        long burst=writes.stream().filter(t->now-t<100).count();
        if(addonWrites.size()+pendingAddon+reserved+cost>PER_SECOND-headroom||burst+pendingPackets+reserved+cost>(urgent?8:PER_100MS))return false;
        reservations.addLast(new Reservation(now,cost));return true;
    }
    public synchronized String summary(long now){prune(now);return "total_writes_1s="+writes.size()+" addon_writes_1s="+addonWrites.size()+" total_writes_100ms="+writes.stream().filter(t->now-t<100).count()+" queued="+pendingPackets+" queued_addon="+pendingAddon+" reserved="+reservations.stream().mapToInt(Reservation::cost).sum()+" limits=50 addon/1s (normal+urgent),5 total/100ms urgent=8 total/100ms; no 5s limit";}
}
