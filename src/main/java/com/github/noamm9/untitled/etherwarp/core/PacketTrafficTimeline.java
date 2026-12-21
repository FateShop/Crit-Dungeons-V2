package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;

/** Bounded metadata-only trace, emitted on a rate-limit warning rather than per packet. */
public final class PacketTrafficTimeline {
    private record Entry(long time,String stage,String type,String source) {}
    private final ArrayDeque<Entry> entries=new ArrayDeque<>();
    public synchronized void record(long now,String stage,String type,String source) {
        entries.addLast(new Entry(now,stage,type,source));
        while(entries.size()>1024||!entries.isEmpty()&&now-entries.peekFirst().time()>10000)entries.removeFirst();
    }
    public synchronized List<String> recent(long now) {
        return recent(now,2000);
    }
    public synchronized List<String> recent(long now,long windowMillis) {
        if(windowMillis<0||windowMillis>10000)throw new IllegalArgumentException("Trace window outside retained history");
        return entries.stream().filter(e->now-e.time()<=windowMillis).map(e->"t="+(e.time()-now)+"ms "+e.stage()+" "+e.type()+" source="+e.source()).toList();
    }
    public synchronized void clear(){entries.clear();}
}
