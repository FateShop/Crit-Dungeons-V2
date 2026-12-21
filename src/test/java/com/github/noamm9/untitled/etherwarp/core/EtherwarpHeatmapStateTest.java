package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

public final class EtherwarpHeatmapStateTest {
    private static int checks;
    private static void check(boolean ok,String reason){checks++;if(!ok)throw new AssertionError(reason);}
    public static void run() {
        Block a=new Block(2,0,2),b=new Block(20,0,2),negative=new Block(-1,0,2);
        var boxes=List.of(Box.FULL);
        var state=new EtherwarpHeatmapState(Map.of(a,1.0,b,.5,negative,.25));
        state.seed(a,boxes);state.seed(b,boxes);state.seed(negative,boxes);
        check(state.changed(a.above(2),1.8,.6)==1,"Headroom change must queue the support below");
        check(!state.visible().containsKey(a)&&state.visible().containsKey(b),"One dirty landing must not hide the rest of the room");
        check(state.visible().containsKey(negative),"Other chunks must stay colored");
        var stale=state.next();state.changed(a,1.8,.6);state.changed(a,1.8,.6);
        check(state.pending()==1,"Repeated terrain updates must coalesce");
        check(!state.complete(stale,boxes),"Old validation must not resurrect a changed support");
        var current=state.next();check(state.complete(current,List.of()),"Latest validation should commit");
        check(!state.visible().containsKey(a)&&state.visible().containsKey(b),"Removed support stays hidden without hiding its neighbors");
        state.changed(a,1.8,.6);var deferred=state.next();state.defer(deferred);
        check(state.pending()==1&&!state.visible().containsKey(a),"Unknown terrain waits locally");
        check(state.complete(state.next(),boxes)&&state.visible().containsKey(a),"Restored support can regain its overlay");
        check(state.score(a)==1.0,"Rechecking a surface must retain its historical connectivity estimate");
        check(state.changed(new Block(200,70,200),1.8,.6)==0&&state.pending()==0,"Unrelated update must not create work");
        state.chunkChanged(-1,0);
        check(!state.visible().containsKey(negative)&&state.visible().containsKey(a)&&state.visible().containsKey(b),"Chunk replacement must affect only that chunk, including negative coordinates");
        check(state.pending()==1,"Chunk invalidation queues only its own scored supports");
        state.complete(state.next(),boxes);state.enqueueAll();
        check(state.visible().isEmpty()&&state.pending()==3,"Newly matched cached scores require individual surface checks");
        state.complete(state.next(),boxes);
        check(state.visible().size()==1&&state.pending()==2,"Cached heat map becomes visible progressively");
        var order=new EtherwarpHeatmapState(Map.of(a,1.0,b,.5,negative,.25));order.enqueueAll();
        order.prioritize(new Vec(2,0,2));
        check(order.next().block().equals(a),"Nearby supports should display before distant cached supports");
        order.changed(b,1.8,.6);
        check(order.next().block().equals(b),"Changed supports must take priority over a large cache warmup queue");
        // Compare localized invalidation with an independent brute-force coordinate oracle.
        Random random=new Random(7834);
        for(int trial=0;trial<200;trial++) {
            var scores=new HashMap<Block,Double>();
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=0;y<=3;y++)scores.put(new Block(x,y,z),.5);
            var candidate=new EtherwarpHeatmapState(scores);scores.keySet().forEach(block->candidate.seed(block,boxes));
            var changed=new Block(random.nextInt(15)-7,random.nextInt(10)-2,random.nextInt(15)-7);
            var expected=new HashSet<Block>();
            for(Block block:scores.keySet())if(Math.abs(block.x()-changed.x())<=1&&Math.abs(block.z()-changed.z())<=1&&
                block.y()>=changed.y()-3&&block.y()<=changed.y()+1)expected.add(block);
            candidate.changed(changed,1.8,.6);
            var missing=new HashSet<>(scores.keySet());missing.removeAll(candidate.visible().keySet());
            check(missing.equals(expected)&&candidate.pending()==expected.size(),"Localized headroom/support invalidation differs from oracle");
        }
        System.out.println("PASS heat map local validation: "+checks+" checks");
    }
}
