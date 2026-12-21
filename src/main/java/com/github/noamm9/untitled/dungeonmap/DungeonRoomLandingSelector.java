package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import java.util.function.BooleanSupplier;
import com.github.noamm9.untitled.etherwarp.core.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Resolves floor height from immutable recorded geometry, not from a map anchor's missing Y coordinate. */
public final class DungeonRoomLandingSelector {
    public record Column(int x,int z) {}
    private record Candidate(Block block,double score) {}
    public static List<Block> find(EtherwarpWorldSnapshot world,EtherwarpRules rules,List<Column> columns,Vec source,
                                   double preferredX,double preferredZ,Integer roof,Set<Block> rejected,int limit,BooleanSupplier stop) {
        if(limit<1)throw new IllegalArgumentException("Invalid destination limit");
        var validator=new EtherwarpLandingValidator();
        var found=new ArrayList<Candidate>();
        int min=world.min.y(),max=world.min.y()+world.sizeY-3;
        if(roof!=null)max=Math.min(max,roof-3);
        for(Column column:new LinkedHashSet<>(columns))for(int y=min;y<=max;y++) {
            if(stop.getAsBoolean())return List.of();
            Block block=new Block(column.x(),y,column.z());
            if(rejected.contains(block)||world.get(block).collision().isEmpty())continue;
            var landing=validator.validate(block,world,rules);
            if(!landing.valid())continue;
            // Without roof metadata, require a recorded ceiling so an exposed roof is not mistaken for the room interior.
            if(roof==null) {
                boolean ceiling=false;
                for(int cy=y+3;cy<=Math.min(y+96,world.min.y()+world.sizeY-1);cy++) {
                    var cell=world.get(new Block(column.x(),cy,column.z()));
                    if(cell.known()&&!cell.collision().isEmpty()){ceiling=true;break;}
                }
                if(!ceiling)continue;
            }
            Vec feet=landing.feet();
            double preferred=Math.hypot(feet.x()-preferredX,feet.z()-preferredZ);
            double score=Math.abs(feet.y()-source.y())*8+feet.distance(source)+preferred*.15;
            found.add(new Candidate(block,score));
        }
        found.sort(Comparator.comparingDouble(Candidate::score));
        return found.stream().limit(limit).map(Candidate::block).toList();
    }
}
