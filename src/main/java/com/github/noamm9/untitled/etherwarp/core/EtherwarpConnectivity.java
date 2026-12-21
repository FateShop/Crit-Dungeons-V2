package com.github.noamm9.untitled.etherwarp.core;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.*;
import java.util.zip.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Derived, directed room-local connectivity. Failed finite ray tests are not impossibility proofs. */
public final class EtherwarpConnectivity {
    private EtherwarpConnectivity() {}
    public record Score(Block block,int incoming,int outgoing) {
        public int value(){return incoming+outgoing;}
    }
    public record Scan(List<Score> scores,long rays) {
        public Scan {scores=List.copyOf(scores);}
    }
    public static double normalized(int value,int maximum) {
        return maximum<=0?0:Math.clamp((double)value/maximum,0,1);
    }
    /** Coordinates must already be room-relative. Geometry, rules and mode are the cache contract. */
    public static String fingerprint(EtherwarpWorldSnapshot world,EtherwarpRules rules,boolean full,int samples,
                                     BooleanSupplier stop) throws IOException {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            var out=new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),digest));
            // Historical cache schema marker. Keep stable while geometry and sampling are unchanged.
            out.writeUTF("crits-connectivity-v1-mc26.2-noamm1.3.4");
            out.writeUTF(rules.toString());out.writeBoolean(full);out.writeInt(samples);
            out.writeInt(world.sizeX);out.writeInt(world.sizeY);out.writeInt(world.sizeZ);
            // Hash each distinct shape once, then its stable traversal ID for every cell.
            var ids=new HashMap<EtherwarpWorldSnapshot.Cell,Integer>();
            for(int y=0;y<world.sizeY;y++) {
                check(stop);
                for(int z=0;z<world.sizeZ;z++)for(int x=0;x<world.sizeX;x++) {
                    var c=world.get(new Block(x,y,z));Integer id=ids.get(c);
                    if(id==null) {
                        id=ids.size();ids.put(c,id);out.writeBoolean(true);
                        out.writeBoolean(c.known());out.writeBoolean(c.passable());out.writeBoolean(c.clearanceBlocked());out.writeBoolean(c.carpet());out.writeBoolean(c.slime());
                        for(var boxes:List.of(c.collision(),c.outline())) {
                            out.writeInt(boxes.size());for(var b:boxes) {
                                out.writeDouble(b.x0());out.writeDouble(b.y0());out.writeDouble(b.z0());
                                out.writeDouble(b.x1());out.writeDouble(b.y1());out.writeDouble(b.z1());
                            }
                        }
                    } else out.writeBoolean(false);
                    out.writeInt(id);
                }
            }
            out.close();return HexFormat.of().formatHex(digest.digest());
        } catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    public static Scan scan(EtherwarpWorldSnapshot world,EtherwarpRules rules,boolean full,int samples,
                            BooleanSupplier stop,BiConsumer<Integer,Integer> progress) {
        var blocks=new ArrayList<Block>();var feet=new ArrayList<Vec>();
        var validator=new EtherwarpLandingValidator();
        for(int y=0;y<world.sizeY;y++) {
            check(stop);
            for(int z=0;z<world.sizeZ;z++)for(int x=0;x<world.sizeX;x++) {
                var b=new Block(x,y,z);if(world.get(b).passable())continue;
                var landing=validator.validate(b,world,rules);
                if(landing.valid()) {
                    if(blocks.size()>=20000)throw new IllegalStateException("Room exceeds 20,000 landing scan limit");
                    blocks.add(b);feet.add(landing.feet());
                }
            }
        }
        int n=blocks.size();int[] incoming=new int[n],outgoing=new int[n];long rays=0;
        var index=new HashMap<Block,Integer>();for(int i=0;i<n;i++)index.put(blocks.get(i),i);
        var targeting=new EtherwarpTargeting();
        var graph=n==0?null:new EtherwarpRayGraph(world,rules,blocks.getFirst(),List.of(),samples);
        progress.accept(0,n);
        for(int i=0;i<n;i++) {
            check(stop);
            if(full) {
                var eye=feet.get(i).add(new Vec(0,rules.eyeHeight(),0));
                for(int j=0;j<n;j++) {
                    check(stop);if(i==j)continue;
                    var b=blocks.get(j);
                    // Conservative point-to-unit-cell range rejection, including diagonal faces.
                    double dx=Math.max(0,Math.max(b.x()-eye.x(),eye.x()-b.x()-1));
                    double dy=Math.max(0,Math.max(b.y()-eye.y(),eye.y()-b.y()-1));
                    double dz=Math.max(0,Math.max(b.z()-eye.z(),eye.z()-b.z()-1));
                    if(dx*dx+dy*dy+dz*dz>rules.range()*rules.range())continue;
                    var result=targeting.findValidEtherwarpAim(feet.get(i),b,world,rules,stop);rays+=result.rays();
                    if(result.aim()!=null){outgoing[i]++;incoming[j]++;}
                }
            } else {
                for(var b:graph.outgoing(feet.get(i),stop)) {
                    Integer j=index.get(b);if(j!=null&&j!=i){outgoing[i]++;incoming[j]++;}
                }
            }
            progress.accept(i+1,n);
        }
        check(stop);
        var scores=new ArrayList<Score>();for(int i=0;i<n;i++)scores.add(new Score(blocks.get(i),incoming[i],outgoing[i]));
        return new Scan(scores,full?rays:graph==null?0:graph.totalRays());
    }
    private static void check(BooleanSupplier stop) {
        if(stop.getAsBoolean())throw new EtherwarpPathSearch.Interrupted("Room scan canceled");
    }
    public static Optional<Scan> load(Path directory,String key) {
        if(!key.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid cache key");
        try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(directory.resolve(key+".gz"))))) {
            if(in.readInt()!=0x43525031||!in.readUTF().equals(key))return Optional.empty();
            int n=in.readInt();long rays=in.readLong();if(n<0||n>20000||rays<0)return Optional.empty();
            var scores=new ArrayList<Score>();var seen=new HashSet<Block>();
            for(int i=0;i<n;i++) {
                var b=new Block(in.readInt(),in.readInt(),in.readInt());int incoming=in.readInt(),outgoing=in.readInt();
                if(b.x()<0||b.x()>256||b.y()<0||b.y()>1024||b.z()<0||b.z()>256||
                    incoming<0||incoming>=n||outgoing<0||outgoing>=n||!seen.add(b))return Optional.empty();
                scores.add(new Score(b,incoming,outgoing));
            }
            if(in.read()!=-1)return Optional.empty();return Optional.of(new Scan(scores,rays));
        }catch(IOException|RuntimeException invalid){return Optional.empty();}
    }
    public static void save(Path directory,String key,Scan scan) throws IOException {
        if(!key.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid cache key");
        Files.createDirectories(directory);Path temp=Files.createTempFile(directory,"scan-",".tmp");
        try {
            try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(temp)))) {
                out.writeInt(0x43525031);out.writeUTF(key);out.writeInt(scan.scores().size());out.writeLong(scan.rays());
                for(var s:scan.scores()){out.writeInt(s.block().x());out.writeInt(s.block().y());out.writeInt(s.block().z());out.writeInt(s.incoming());out.writeInt(s.outgoing());}
            }
            try {Files.move(temp,directory.resolve(key+".gz"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,directory.resolve(key+".gz"),StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(temp);}
    }
}
