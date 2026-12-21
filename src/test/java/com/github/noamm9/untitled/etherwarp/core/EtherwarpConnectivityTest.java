package com.github.noamm9.untitled.etherwarp.core;

import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

public final class EtherwarpConnectivityTest {
    private static final EtherwarpRules RULES=new EtherwarpRules(5,true,false,false,1.62,.6,1.8,128);
    private static int assertions;
    private static void check(boolean ok,String detail){assertions++;if(!ok)throw new AssertionError(detail);}
    private static EtherwarpWorldSnapshot world(boolean high) {
        short[] data=new short[5*12*5];
        data[(0*5+2)*5+2]=1;
        if(high)data[(6*5+2)*5+2]=1;
        return new EtherwarpWorldSnapshot(new Block(0,0,0),5,12,5,data,List.of(Cell.AIR,Cell.SOLID),1);
    }
    public static void run() {
        try {
            var w=world(true);
            var scan=EtherwarpConnectivity.scan(w,RULES,true,128,()->false,(a,b)->{});
            check(scan.scores().size()==2,"Every eligible landing must be scored");
            var low=scan.scores().stream().filter(s->s.block().y()==0).findFirst().orElseThrow();
            var high=scan.scores().stream().filter(s->s.block().y()==6).findFirst().orElseThrow();
            check(low.outgoing()==1&&low.incoming()==0,"Upward link must be directed");
            check(high.outgoing()==0&&high.incoming()==1,"Reverse link must not be invented");
            var sampled=EtherwarpConnectivity.scan(w,RULES,false,4096,()->false,(a,b)->{});
            check(sampled.scores().size()==2,"Sampling must include zero-degree landings");
            check(sampled.scores().stream().mapToInt(EtherwarpConnectivity.Score::incoming).sum()==
                sampled.scores().stream().mapToInt(EtherwarpConnectivity.Score::outgoing).sum(),"Directed degree sums must agree");
            check(EtherwarpConnectivity.normalized(0,0)==0,"Isolated room must be red");
            check(EtherwarpConnectivity.normalized(7,7)==1,"Maximum must be green");
            check(EtherwarpConnectivity.normalized(2,8)==.25,"Linear degree normalization");
            String key=EtherwarpConnectivity.fingerprint(w,RULES,true,128,()->false);
            check(key.equals(EtherwarpConnectivity.fingerprint(w,RULES,true,128,()->false)),"Stable geometry hash");
            check(!key.equals(EtherwarpConnectivity.fingerprint(world(false),RULES,true,128,()->false)),"Changed geometry invalidates cache");
            check(!key.equals(EtherwarpConnectivity.fingerprint(w,RULES,false,128,()->false)),"Scan mode invalidates cache");
            var altered=new EtherwarpRules(4,true,false,false,1.62,.6,1.8,128);
            check(!key.equals(EtherwarpConnectivity.fingerprint(w,altered,true,128,()->false)),"Rule changes invalidate cache");
            Path directory=Files.createTempDirectory("crits-connectivity-test-");
            try {
                EtherwarpConnectivity.save(directory,key,scan);
                check(EtherwarpConnectivity.load(directory,key).orElseThrow().equals(scan),"Saved directed counts round trip");
                var library=new EtherwarpConnectivityCache();
                String descriptor="d".repeat(64);
                library.describe(directory,descriptor,key);
                var second=EtherwarpConnectivity.fingerprint(w,RULES,false,4096,()->false);
                EtherwarpConnectivity.save(directory,second,sampled);
                Files.write(directory.resolve("unrelated.txt"),new byte[]{1});
                check(library.preload(directory,()->false)==2,"Preload every valid saved room before visiting it");
                check(library.residentRooms()==2&&library.residentLandings()==4,"Report resident rooms and landings");
                check(library.find(key).orElseThrow().equals(scan),"Preloaded scan available without a disk lookup");
                Files.write(directory.resolve("e".repeat(64)+".room"),new byte[]{(byte)0xff});
                var fresh=new EtherwarpConnectivityCache();
                check(fresh.preload(directory,()->false)==2,"Corrupt identity index cannot prevent other rooms preloading");
                check(fresh.findRoom(descriptor).orElseThrow().equals(scan),"Room identity index must preload before the first visit");
                check(fresh.findRoom("e".repeat(64)).isEmpty(),"Unknown room identity must not borrow another room's scores");
                var a=new Block(2,0,2);var b=new Block(80,0,2);
                library.bind("A","geometry-A","sampled",RULES,Map.of(a,1.0));
                library.bind("B","geometry-B","sampled",RULES,Map.of(b,.5));
                check(library.binding("A").orElseThrow().scores().containsKey(a),"Entering B must retain A's scores");
                check(library.priorities(RULES,"sampled").size()==2,"Search can use every retained dungeon room");
                check(library.priorities(altered,"sampled").isEmpty(),"Different rules cannot use old bindings");
                check(library.priorities(RULES,"full").isEmpty(),"Different scan mode cannot use old bindings");
                library.invalidate("A");
                check(library.binding("A").orElseThrow().scores().containsKey(a),"Terrain changes retain data in memory");
                check(library.priorities(RULES,"sampled").equals(Map.of(b,.5)),"Dirty geometry cannot influence live ranking");
                check(library.residentRooms()==2,"Invalidation must not evict the scan library");
                library.resetDungeon();
                check(library.boundRooms()==0,"New dungeon removes old world-coordinate placements");
                check(library.residentRooms()==2&&library.find(key).isPresent(),"New dungeon keeps room-relative scores resident");
                check(library.findRoom(descriptor).isPresent(),"New dungeon keeps room identity lookup resident");
                Files.delete(directory.resolve(second+".gz"));
                Files.delete(directory.resolve(key+".gz"));
                check(library.find(key).isPresent(),"Resident reuse must not depend on another disk read");
                var canceledLibrary=new EtherwarpConnectivityCache();boolean stopped=false;
                try {canceledLibrary.preload(directory,()->true);}catch(EtherwarpPathSearch.Interrupted e){stopped=true;}
                check(stopped&&canceledLibrary.residentRooms()==0,"Canceled preload cannot publish partial data");
                EtherwarpConnectivity.save(directory,key,scan);
                Files.write(directory.resolve(key+".gz"),new byte[]{1,2,3});
                check(EtherwarpConnectivity.load(directory,key).isEmpty(),"Corrupt cache must rescan");
                var corruptLibrary=new EtherwarpConnectivityCache();
                check(corruptLibrary.preload(directory,()->false)==0,"Preload skips corrupt and unrelated files");
                check(corruptLibrary.findRoom(descriptor).isEmpty(),"Room index cannot activate a corrupt or missing scan");
            } finally {
                try(var files=Files.list(directory)){for(Path p:files.toList())Files.delete(p);}Files.delete(directory);
            }
            boolean canceled=false;
            try {EtherwarpConnectivity.scan(w,RULES,true,128,()->true,(a,b)->{});}
            catch(EtherwarpPathSearch.Interrupted expected){canceled=true;}
            check(canceled,"Cancellation must not return a partial score table");
            int[][] hub=new int[102][];hub[0]=new int[100];for(int i=1;i<=100;i++)hub[0][i-1]=i;
            hub[100]=new int[]{101};
            var plain=search(hub,false);var ranked=search(hub,true);
            check(plain.steps().size()==2&&ranked.steps().size()==2,"Ranking must preserve hop count");
            check(ranked.expanded()<plain.expanded(),"Hub priority should reduce this fixture's work");
            System.out.println("Connectivity hub fixture: plain="+plain.expanded()+", ranked="+ranked.expanded()+" expanded; both 2 hops (synthetic, not a game benchmark)");
            // Independent FIFO oracle checks priorities cannot sacrifice shortest hops or prune necessary low-score nodes.
            Random random=new Random(2391);
            for(int trial=0;trial<200;trial++) {
                int n=20;int[][] edges=new int[n][];
                for(int i=0;i<n;i++){var out=new ArrayList<Integer>();for(int j=0;j<n;j++)if(i!=j&&random.nextDouble()<.1)out.add(j);edges[i]=out.stream().mapToInt(v->v).toArray();}
                int[] distance=new int[n];Arrays.fill(distance,-1);distance[0]=0;var q=new ArrayDeque<Integer>();q.add(0);
                while(!q.isEmpty()){int v=q.remove();for(int next:edges[v])if(distance[next]<0){distance[next]=distance[v]+1;q.add(next);}}
                var route=search(edges,true);
                check(distance[n-1]<0?route.status()==EtherwarpPathSearch.Status.NO_ROUTE_PROVEN:route.steps().size()==distance[n-1],"Ranked BFS diverged from independent shortest-hop oracle");
            }
            System.out.println("PASS connectivity: "+assertions+" assertions");
        }catch(java.io.IOException e){throw new AssertionError(e);}
    }
    private static EtherwarpPathSearch.Route search(int[][] edges,boolean rank) {
        var graph=new EtherwarpPathSearch.Graph() {
            public Iterable<Block> candidates(Vec source,BooleanSupplier stop) {
                int[] out=edges[(int)source.x()];return out==null?List.of():Arrays.stream(out).mapToObj(i->new Block(i,0,0)).toList();
            }
            public Result edge(Vec source,Block b,BooleanSupplier stop){return new Result(new Aim(b,b.origin(),new Rotation(0,0),b.origin(),source),null,1);}
            public boolean certified(){return true;}
            public double priority(Block b){return rank?b.x():0;}
        };
        return new EtherwarpPathSearch().search(new Vec(0,0,0),new Block(edges.length-1,0,0),null,graph,1,1000,10000,()->false,p->{});
    }
}
