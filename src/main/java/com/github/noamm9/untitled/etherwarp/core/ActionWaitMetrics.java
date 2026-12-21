package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;

/** Contiguous admission waits only; idle gaps and another controller's work are not wait time. */
public final class ActionWaitMetrics {
    public record Row(String action,String reason,long denials,long waitedMs) {}
    private static final class Entry {
        String reason;long first,last;
        final Map<String,Long> counts=new HashMap<>(),totals=new HashMap<>();
        long span(long now){return Math.max(0,(now-last<=150?now:last)-first);}
        void close(long now){if(reason!=null){totals.merge(reason,span(now),Long::sum);reason=null;}}
    }
    private final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();
    public synchronized void denied(String action,String reason,long now) {
        var e=entries.computeIfAbsent(action,k->new Entry());
        if(e.reason!=null&&(!e.reason.equals(reason)||now-e.last>150))e.close(now);
        if(e.reason==null){e.reason=reason;e.first=now;}
        e.last=now;e.counts.merge(reason,1L,Long::sum);
        while(entries.size()>128)entries.remove(entries.keySet().iterator().next());
    }
    public synchronized void allowed(String action,long now){var e=entries.get(action);if(e!=null)e.close(now);}
    public synchronized List<Row> snapshot(long now) {
        var result=new ArrayList<Row>();
        entries.forEach((action,e)->e.counts.forEach((reason,count)->result.add(new Row(action,reason,count,
            e.totals.getOrDefault(reason,0L)+(reason.equals(e.reason)?e.span(now):0)))));
        result.sort(Comparator.comparingLong(Row::waitedMs).reversed());return List.copyOf(result);
    }
    public synchronized void reset(){entries.clear();}
}
