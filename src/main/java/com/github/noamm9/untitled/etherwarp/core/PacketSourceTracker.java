package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;

/** Bounded identity tags carry send-site attribution across the client/Netty thread boundary. */
public final class PacketSourceTracker {
    private record Tag(Object packet,String source,long time) {}
    private final IdentityHashMap<Object,Tag> tags=new IdentityHashMap<>();
    private final ArrayDeque<Tag> order=new ArrayDeque<>();
    public synchronized void tag(Object packet,String source,long now) {
        prune(now);
        if(tags.containsKey(packet))return;
        var tag=new Tag(packet,source,now);tags.put(packet,tag);order.addLast(tag);
        while(order.size()>4096)tags.remove(order.removeFirst().packet());
    }
    /** Explicit ownership of a vanilla input packet, assigned before it reaches the channel queue. */
    public synchronized boolean claimNative(Object packet,String source,long now) {
        if(!source.startsWith("addon/"))throw new IllegalArgumentException("Native ownership must identify an addon");
        prune(now);var old=tags.get(packet);
        if(old==null){tag(packet,source,now);return true;}
        if(!old.source().startsWith("client-other/"))return false;
        // Preserve original age/order so repeated attribution cannot extend retention or add stale queue entries.
        tags.put(packet,new Tag(packet,source,old.time()));return true;
    }
    public synchronized String source(Object packet,long now) {
        prune(now);var tag=tags.get(packet);return tag==null?"unattributed-write":tag.source();
    }
    private void prune(long now) {
        while(!order.isEmpty()&&now-order.peekFirst().time()>30000)tags.remove(order.removeFirst().packet());
    }
    public synchronized int size(){return tags.size();}
    public static boolean addon(String source) {
        return source.startsWith("auto-clear/")||source.startsWith("etherwarp/")||source.startsWith("blood-run/")||source.startsWith("addon/");
    }
    public static String classify(StackTraceElement[] frames) {
        for(var f:frames) {
            String c=f.getClassName(),m=f.getMethodName();
            if(c.endsWith(".DungeonClearCombat"))return "auto-clear/"+m;
            if(c.endsWith(".EtherwarpPacketSender"))return "etherwarp/"+m;
            if(c.endsWith(".DungeonBloodClear"))return "blood-run/"+m;
        }
        for(var f:frames) {
            String c=f.getClassName(),m=f.getMethodName();
            if(c.startsWith("com.github.noamm9.untitled.")&&!c.contains("Diagnostics")&&!c.contains("PacketSourceTracker"))return "addon/"+c.substring(c.lastIndexOf('.')+1)+"."+m;
        }
        for(var f:frames) {
            String c=f.getClassName(),m=f.getMethodName();
            if(c.startsWith("com.github.noamm9.")&&!c.startsWith("com.github.noamm9.untitled."))return "upstream/"+c.substring(c.lastIndexOf('.')+1)+"."+m;
        }
        // This identifies the call site, not the human/mod responsible for a vanilla input action.
        for(var f:frames) {
            String c=f.getClassName();
            if(c.equals("net.minecraft.client.player.LocalPlayer")||c.equals("net.minecraft.client.multiplayer.MultiPlayerGameMode")||c.equals("net.minecraft.client.Minecraft"))
                return "client-other/"+c.substring(c.lastIndexOf('.')+1)+"."+f.getMethodName();
        }
        return "client-other/unknown";
    }
}
