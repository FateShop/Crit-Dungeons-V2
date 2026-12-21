package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.*;
import static com.github.noamm9.untitled.dungeonmap.DungeonRoomTravelPolicy.*;

public final class DungeonRoomTravelTest {
    private static int checks;
    private static void check(boolean value){if(!value)throw new AssertionError("Room travel assertion "+(checks+1));checks++;}
    public static void main(String[] args) {
        check(arrival(true,false,true,true)==Outcome.WAIT); // Crossing the selected room mid-route must not arm combat.
        check(arrival(true,true,true,true)==Outcome.WAIT);
        check(arrival(false,false,true,true)==Outcome.FAIL); // Rejected/timed-out hops cannot become arrival.
        check(arrival(false,true,false,true)==Outcome.FAIL);
        check(arrival(false,true,true,true)==Outcome.START_CLEAR);
        check(arrival(false,true,true,false)==Outcome.FINISH);
        var rules=new EtherwarpRules(61,true,false,false,1.27,.6,1.8,768);
        var columns=List.of(new DungeonRoomLandingSelector.Column(8,8),new DungeonRoomLandingSelector.Column(12,12));
        var f=new Fixture();Block near=new Block(8,4,8),far=new Block(12,4,12),roof=new Block(8,10,8);
        f.put(near,Cell.SOLID);f.put(far,Cell.SOLID);f.put(roof,Cell.SOLID);
        Vec source=new Vec(.5,5.05,.5);
        var goals=DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,10,Set.of(),16,()->false);
        check(goals.size()==2);check(goals.getFirst().equals(near));check(!goals.contains(roof));
        check(goals.stream().allMatch(b->new EtherwarpLandingValidator().validate(b,f.world(),rules).valid()));
        var unknownRoof=DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,null,Set.of(),16,()->false);
        check(unknownRoof.equals(List.of(near))); // The unroofed surface is not assumed to be a room interior.
        var rejected=DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,10,Set.of(near),16,()->false);
        check(rejected.equals(List.of(far)));
        f.put(near.above(1),Cell.UNKNOWN);
        check(DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,10,Set.of(),16,()->false).equals(List.of(far)));
        for(int y=6;y<=10;y++)f.put(new Block(far.x(),y,far.z()),Cell.SOLID);
        check(DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,10,Set.of(),16,()->false).isEmpty());
        check(DungeonRoomLandingSelector.find(new Fixture().world(),rules,columns,source,8,8,10,Set.of(),16,()->false).isEmpty());
        check(DungeonRoomLandingSelector.find(f.world(),rules,columns,source,8,8,10,Set.of(),16,()->true).isEmpty());
        // Selection searches only the supplied room columns, never a convenient neighboring-room floor.
        var outside=new Fixture();outside.put(new Block(1,4,1),Cell.SOLID);
        check(DungeonRoomLandingSelector.find(outside.world(),rules,columns,source,8,8,10,Set.of(),16,()->false).isEmpty());
        System.out.println("Dungeon room travel: "+checks+" checks passed.");
    }
    private static final class Fixture {
        private final short[] data=new short[24*16*24];
        private final List<Cell> palette=new ArrayList<>(List.of(Cell.AIR,Cell.SOLID,Cell.UNKNOWN));
        void put(Block b,Cell value){data[(b.y()*24+b.z())*24+b.x()]=(short)palette.indexOf(value);}
        EtherwarpWorldSnapshot world(){return new EtherwarpWorldSnapshot(new Block(0,0,0),24,16,24,data,palette,1);}
    }
}
