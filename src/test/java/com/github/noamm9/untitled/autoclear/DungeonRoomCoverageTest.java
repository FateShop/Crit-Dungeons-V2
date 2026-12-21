package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block;
import com.github.noamm9.untitled.etherwarp.core.*;
import com.github.noamm9.untitled.dungeonmap.DungeonRoomLandingSelector;
import com.github.noamm9.untitled.dungeonmap.DungeonRoomLandingSelector.Column;
import static com.github.noamm9.untitled.autoclear.DungeonRoomCoverage.*;
import static com.github.noamm9.untitled.autoclear.DungeonBloodPolicy.*;

public final class DungeonRoomCoverageTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        var a=new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Room("a",List.of(new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Tile(0,0)),100);
        var b=new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Room("b",List.of(new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Tile(32,0)),100);
        var entryLayout=new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Layout(List.of(a,b),List.of(new com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Door("a","b",16,0,true)));
        var entry=com.github.noamm9.untitled.dungeonmap.DungeonEntranceLandings.columns(entryLayout,"a","b");
        check(entry.contains(new Column(17,0))&&entry.contains(new Column(18,1)),"Narrow doorway entries include one/two blocks inside, skipped by the old coarse grid");
        check(entry.stream().allMatch(c->c.x()>=17&&c.x()<=22),"Entrance targets must stay on the destination side");
        check(com.github.noamm9.untitled.dungeonmap.DungeonEntranceLandings.columns(entryLayout,"a","a").isEmpty(),"Same-room movement retains ordinary floor selection");
        check(com.github.noamm9.untitled.dungeonmap.DungeonEntranceLandings.columns(entryLayout,"unknown","b").isEmpty(),"Unknown corridor never invents a door");
        check(!KeyPickupRecovery.mayReposition(1199,1000,0),"Key recovery waits briefly for pickup before moving again");
        check(!KeyPickupRecovery.mayReposition(1500,699,0),"Repositionings cannot burst without settlement");
        check(KeyPickupRecovery.mayReposition(2000,2000,0)&&KeyPickupRecovery.mayReposition(6000,2000,2),"Stalled pickup allows three spaced recovery moves");
        check(!KeyPickupRecovery.mayReposition(6000,1000,3),"Key retry count remains bounded");
        var one=List.of(new Section(0,0));
        check(columns(one).size()==961,"Full 1x1 room includes edge columns");
        check(columns(one).contains(new Column(-15,15)),"Corners must not be dropped by a central grid");
        var horizontal=List.of(new Section(0,0),new Section(32,0));
        var vertical=List.of(new Section(0,0),new Section(0,32));
        check(columns(horizontal).size()==63*31&&columns(vertical).size()==63*31,"1x2 rooms cover both orientations and their internal joining strip");
        var square=List.of(new Section(0,0),new Section(32,0),new Section(0,32),new Section(32,32));
        check(columns(square).size()==63*63&&columns(square).contains(new Column(16,16)),"2x2 room includes the central junction");
        var five=new ArrayList<Section>();var fiveVertical=new ArrayList<Section>();
        for(int i=0;i<5;i++){five.add(new Section(i*32,0));fiveVertical.add(new Section(0,i*32));}
        check(columns(five).size()==159*31&&columns(fiveVertical).size()==159*31,"5x1 rooms cannot be truncated at a fixed number of sections");
        check(columns(five).contains(new Column(143,15)),"Far edge of the fifth section must remain available");
        var ell=List.of(new Section(0,0),new Section(32,0),new Section(0,32));
        check(columns(ell).size()==2945&&!columns(ell).contains(new Column(32,32)),"L-shaped room must not invent the missing fourth section");
        var source=new Vec(0,69,0);var history=new ArrayList<Vec>();history.add(source);
        var centers=five.stream().map(s->new Vec(s.x(),69,s.z())).toList();
        for(int i=1;i<5;i++) {
            var next=choose(centers,history,history.getLast(),five);
            check(next!=null&&next.x()==i*32,"Room search must visit every section before repeating covered sections");history.add(next);
        }
        check(choose(centers,history,source,five)==null,"Coverage stays distinct from an official room-clear signal");
        var nearby=new Vec(10,69,10);var far=new Vec(128,69,0);
        check(choose(List.of(nearby,far),List.of(source),source,five).equals(far),"A distant untouched section takes priority over more points in the starting section");
        var upper=new Vec(0,75,0);
        check(choose(List.of(nearby,upper),List.of(source),source,five).equals(nearby),"Unvisited horizontal areas precede another height over the same visited position");
        check(choose(List.of(new Vec(0,72.25,0)),List.of(source),source,one)==null,
            "An arrival at the 3.25-block tolerance cannot select the same target forever");
        check(choose(List.of(upper,far),List.of(source),source,five).equals(far),
            "Far untouched room sections beat stacked nearby floors");
        var otherSide=new Vec(-13,69,-13);
        check(choose(List.of(new Vec(1,76,1),otherSide),List.of(source,new Vec(2,69,2)),source,one).equals(otherSide),
            "A 1x1 room explores the other side before nearby vertical ledges");
        var attempted=List.of(new Vec(32,69,0));var nextTwo=ordered(List.of(new Vec(32,69,0),new Vec(64,69,0)),List.of(source),attempted,source,five,2);
        check(nextTwo.getFirst().x()==64&&nextTwo.size()==2,"An obstructed section cannot starve the rest, and failed attempts do not pretend to be visited");
        int sx=160,sz=32,sy=16;short[] cells=new short[sx*sz*sy];
        for(int x=-15;x<=143;x++)for(int z=-15;z<=15;z++)for(int y:new int[]{0,5})cells[((y+1)*sz+z+16)*sx+x+16]=1;
        var world=new EtherwarpWorldSnapshot(new Block(-16,-1,-16),sx,sy,sz,cells,List.of(EtherwarpWorldSnapshot.Cell.AIR,EtherwarpWorldSnapshot.Cell.SOLID),1);
        var rules=new EtherwarpRules(10,true,false,false,1.62,.6,1.8,24);
        var all=DungeonRoomLandingSelector.find(world,rules,columns(five),new Vec(.5,1,.5),0,0,12,Set.of(),Integer.MAX_VALUE,()->false);
        check(all.size()==159*31*2,"Large-room candidate collection must not discard far sections/floors at 512 entries");
        check(all.contains(new Block(143,5,15)),"Far upper-floor corner must survive collection and ordering");
        check(timeout(90000,5)==450000&&timeout(180000,36)==900000,"Search allowance scales with size and remains bounded");
        check(DungeonBloodPolicy.next(false,true,false,true,true,3)==Action.CLEAR,"Available keys/open door must not bypass room-clear confirmation");
        check(DungeonBloodPolicy.next(false,true,true,false,false,1)==Action.WAIT_MAP,"Unknown route never guesses a destination");
        check(DungeonBloodPolicy.next(false,false,false,true,true,0)==Action.TRAVEL,"Entrance/Fairy transit does not wait for a nonexistent combat check");
        check(DungeonBloodPolicy.next(false,true,true,true,false,0)==Action.WAIT_KEY,"Closed door without a known key must not be clicked");
        check(DungeonBloodPolicy.next(false,true,true,true,false,1)==Action.CLICK,"Noamm's has-key state authorizes door interaction after clearing");
        check(DungeonBloodPolicy.next(false,true,true,true,true,0)==Action.TRAVEL,"Observed open door permits travel even after the key is consumed");
        check(DungeonBloodPolicy.next(true,true,false,false,false,0)==Action.ARRIVED,"Run stops on arrival in Blood, without starting Watcher/boss combat");
        System.out.println("Large-room coverage / clear-to-Blood gates: "+checks+" checks passed.");
    }
}
