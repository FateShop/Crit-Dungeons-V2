package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Client-thread overlay state: invalidate local supports, never a whole room for one block update. */
public final class EtherwarpHeatmapState {
    public record Request(Block block,long version) {}
    private final Map<Block,Double> scores;
    private final Map<Block,List<Box>> visible=new LinkedHashMap<>();
    private final Map<Block,Long> versions=new HashMap<>();
    private final LinkedHashSet<Block> pending=new LinkedHashSet<>();
    private final LinkedHashSet<Block> urgent=new LinkedHashSet<>();
    public EtherwarpHeatmapState(Map<Block,Double> scores) {this.scores=Map.copyOf(scores);}
    public Map<Block,List<Box>> visible(){return Collections.unmodifiableMap(visible);}
    public double score(Block block){return scores.getOrDefault(block,0.0);}
    public int pending(){return pending.size();}
    public Set<Block> supports(){return scores.keySet();}
    public void seed(Block block,List<Box> boxes) {if(scores.containsKey(block))visible.put(block,List.copyOf(boxes));}
    public void enqueueAll(){for(Block block:scores.keySet())mark(block);}
    public void prioritize(Vec position) {
        var ordered=new ArrayList<>(pending);
        ordered.sort(Comparator.comparingDouble(b->b.origin().distance(position)));
        pending.clear();pending.addAll(ordered);
    }
    private void mark(Block block) {
        versions.merge(block,1L,Long::sum);pending.add(block);visible.remove(block);
    }
    public int changed(Block changed,double playerHeight,double playerWidth) {
        int count=0,radius=(int)Math.ceil(playerWidth/2),height=(int)Math.ceil(playerHeight)+1;
        // A changed support or body-clearance cell can affect nearby landings below it.
        for(int x=changed.x()-radius;x<=changed.x()+radius;x++)
            for(int z=changed.z()-radius;z<=changed.z()+radius;z++)
                for(int y=changed.y()-height;y<=changed.y()+1;y++) {
                    var b=new Block(x,y,z);if(scores.containsKey(b)){mark(b);urgent.add(b);count++;}
                }
        return count;
    }
    public void chunkChanged(int x,int z) {
        for(Block block:scores.keySet())if(Math.floorDiv(block.x(),16)==x&&Math.floorDiv(block.z(),16)==z)mark(block);
    }
    public Request next() {
        if(pending.isEmpty())return null;
        var iterator=(urgent.isEmpty()?pending:urgent).iterator();var block=iterator.next();iterator.remove();
        pending.remove(block);
        return new Request(block,versions.get(block));
    }
    public void defer(Request request) {
        if(Objects.equals(versions.get(request.block()),request.version())) {urgent.remove(request.block());pending.add(request.block());}
    }
    /** Empty boxes mean this support is no longer landable. Older in-flight checks cannot resurrect it. */
    public boolean complete(Request request,List<Box> boxes) {
        if(!Objects.equals(versions.get(request.block()),request.version()))return false;
        pending.remove(request.block());
        urgent.remove(request.block());
        if(boxes.isEmpty())visible.remove(request.block());else visible.put(request.block(),List.copyOf(boxes));
        return true;
    }
}
