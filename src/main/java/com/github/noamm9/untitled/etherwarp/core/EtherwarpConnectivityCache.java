package com.github.noamm9.untitled.etherwarp.core;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Resident scan library outlives room/run changes; world-coordinate bindings belong to one dungeon. */
public final class EtherwarpConnectivityCache {
    private final Map<String,EtherwarpConnectivity.Scan> resident=new ConcurrentHashMap<>();
    private final Map<String,String> catalog=new ConcurrentHashMap<>();
    private final Map<String,Binding> bindings=new LinkedHashMap<>();
    public record Binding(String signature,String variant,EtherwarpRules rules,Map<Block,Double> scores,boolean valid) {
        public Binding {scores=Map.copyOf(scores);}
    }
    /** Filesystem access belongs on an I/O worker, never the client/render thread. */
    public int preload(Path directory,BooleanSupplier stop) throws IOException {
        var loaded=new HashMap<String,EtherwarpConnectivity.Scan>();
        var descriptors=new HashMap<String,String>();
        if(Files.isDirectory(directory))try(var paths=Files.list(directory)) {
            var iterator=paths.iterator();
            while(iterator.hasNext()) {
                if(stop.getAsBoolean())throw new EtherwarpPathSearch.Interrupted("Cache preload canceled");
                Path path=iterator.next();String name=path.getFileName().toString();
                if(name.matches("[a-f0-9]{64}\\.room")&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Files.size(path)<=128) {
                    try {
                        String key=Files.readString(path).trim();
                        if(key.matches("[a-f0-9]{64}"))descriptors.put(name.substring(0,64),key);
                    } catch(IOException invalid) { /* A corrupt index must not stop other rooms from loading. */ }
                    continue;
                }
                if(!name.matches("[a-f0-9]{64}\\.gz")||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))continue;
                String key=name.substring(0,64);
                EtherwarpConnectivity.load(directory,key).ifPresent(scan->loaded.put(key,scan));
            }
        }
        if(stop.getAsBoolean())throw new EtherwarpPathSearch.Interrupted("Cache preload canceled");
        loaded.forEach(resident::putIfAbsent);
        descriptors.forEach((descriptor,key)->{if(resident.containsKey(key))catalog.putIfAbsent(descriptor,key);});
        return loaded.size();
    }
    public Optional<EtherwarpConnectivity.Scan> find(String fingerprint){return Optional.ofNullable(resident.get(fingerprint));}
    public void remember(String fingerprint,EtherwarpConnectivity.Scan scan){resident.put(fingerprint,scan);}
    public Optional<EtherwarpConnectivity.Scan> findRoom(String descriptor) {
        String key=catalog.get(descriptor);return key==null?Optional.empty():find(key);
    }
    /** Descriptor is an early room-identity hint, not a replacement for a geometry fingerprint. */
    public void describe(Path directory,String descriptor,String fingerprint) throws IOException {
        if(!descriptor.matches("[a-f0-9]{64}")||!fingerprint.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid descriptor");
        catalog.put(descriptor,fingerprint);Files.createDirectories(directory);
        Path temp=Files.createTempFile(directory,"room-",".tmp");
        try {
            Files.writeString(temp,fingerprint);
            try {Files.move(temp,directory.resolve(descriptor+".room"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,directory.resolve(descriptor+".room"),StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(temp);}
    }
    public int residentRooms(){return resident.size();}
    public long residentLandings(){return resident.values().stream().mapToLong(s->s.scores().size()).sum();}
    public void bind(String room,String signature,String variant,EtherwarpRules rules,Map<Block,Double> scores) {
        bindings.put(room,new Binding(signature,variant,rules,scores,true));
    }
    public Optional<Binding> binding(String room){return Optional.ofNullable(bindings.get(room));}
    /** Keep the data resident, but exclude changed terrain from live ranking until checked again. */
    public void invalidate(String room) {
        var old=bindings.get(room);if(old!=null)bindings.put(room,new Binding(old.signature(),old.variant(),old.rules(),old.scores(),false));
    }
    public Map<Block,Double> priorities(EtherwarpRules rules,String variant) {
        var result=new HashMap<Block,Double>();
        for(var b:bindings.values())if(b.valid()&&b.rules().equals(rules)&&b.variant().equals(variant))result.putAll(b.scores());
        return Map.copyOf(result);
    }
    public int boundRooms(){return bindings.size();}
    public void resetDungeon(){bindings.clear();}
}
