package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.Cell;
import static com.github.noamm9.untitled.autoclear.DungeonDoorPassage.State.*;

public final class DungeonDoorPassageTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        check(!DungeonDoorPassage.tryUnkeyedRoute(BLOCKED,false,299),"An unkeyed obstruction gets a fresh geometry recheck first");
        check(DungeonDoorPassage.tryUnkeyedRoute(BLOCKED,false,300),"Unkeyed walking obstruction may attempt a ray-validated teleport route");
        check(!DungeonDoorPassage.tryUnkeyedRoute(BLOCKED,true,1000),"Actual lock blocks must never bypass key/click handling");
        check(!DungeonDoorPassage.tryUnkeyedRoute(UNKNOWN,false,1000),"Missing geometry must wait rather than crossing");
        check(!DungeonDoorPassage.tryUnkeyedRoute(OPEN,false,1000),"Physically open door retains ordinary crossing");
        check(DungeonDoorPassage.waitForEntrance(true,BLOCKED,false,0),"Start gate must not abort immediately");
        check(DungeonDoorPassage.waitForEntrance(true,UNKNOWN,false,1000),"Unloaded opening gate must wait without clicking");
        check(DungeonDoorPassage.waitForEntrance(true,BLOCKED,false,9999),"Entrance wait remains bounded up to its deadline");
        check(!DungeonDoorPassage.waitForEntrance(true,BLOCKED,false,10000),"Entrance wait must eventually time out");
        check(!DungeonDoorPassage.waitForEntrance(true,OPEN,false,500),"Physically open gate must cross immediately");
        check(!DungeonDoorPassage.waitForEntrance(false,BLOCKED,false,0),"Other obstructions must not become automatic start gates");
        check(!DungeonDoorPassage.waitForEntrance(true,BLOCKED,true,0),"Actual Wither/Blood locks must still use key handling");
        var entrance=world(false,false,false,false);
        check(DungeonDoorPassage.probe(entrance,0,0,true,.6,1.8)==OPEN,"Fairy entrance must be passable without a key");
        check(DungeonDoorPassage.probe(entrance,0,0,false,.6,1.8)==OPEN,"Open door must work in either axis");
        var blocked=world(true,false,false,false);
        check(DungeonDoorPassage.probe(blocked,0,0,true,.6,1.8)==BLOCKED,"Fairy exit with actual lock blocks must remain locked");
        check(DungeonDoorPassage.probe(blocked,0,0,false,.6,1.8)==BLOCKED,"Closed door must be blocked in either orientation");
        check(DungeonDoorPassage.probe(blocked,0,0,true,.6,1.5)==BLOCKED,"Sneaking must not misclassify the locked doorway as open");
        check(DungeonDoorPassage.probe(world(false,true,false,false),0,0,true,.6,1.8)==UNKNOWN,"Unloaded doorway must not be assumed open or clicked");
        check(DungeonDoorPassage.probe(world(false,false,true,false),0,0,true,.6,1.8)==OPEN,"Fairy step-down floor must not be confused with a closed door");
        check(DungeonDoorPassage.probe(world(false,false,false,true),0,0,true,.6,1.8)==OPEN,"Open side lane beside an arch column must be usable");
        var physicallyOpen=DungeonDoorPassage.probe(entrance,0,0,true,.6,1.8)==OPEN;
        check(DungeonBloodPolicy.next(false,false,true,true,physicallyOpen,0)==DungeonBloodPolicy.Action.TRAVEL,"Stale WITHER metadata must not require a key for an open entrance");
        check(DungeonBloodPolicy.next(false,false,true,true,false,1)==DungeonBloodPolicy.Action.CLICK,"The separate closed exit still requires a keyed click");
        // A teammate may open the door while we are approaching, waiting for a key, or awaiting our own click.
        for(String phase:List.of("approach","wait-key","wait-open")) {
            check(DungeonDoorPassage.probe(blocked,0,0,true,.6,1.8)==BLOCKED,"Initial closed state fixture");
            var after=DungeonDoorPassage.probe(entrance,0,0,true,.6,1.8);
            check(DungeonBloodPolicy.next(false,false,true,true,after==OPEN,0)==DungeonBloodPolicy.Action.TRAVEL,
                "Observed teammate opening must permit travel without another key/click during "+phase);
        }
        System.out.println("Fairy/teammate doorway geometry: "+checks+" checks passed.");
    }
    private static EtherwarpWorldSnapshot world(boolean locked,boolean unknown,boolean stepDown,boolean centerColumn) {
        int n=9,sy=10;short[] data=new short[n*n*sy];if(unknown)Arrays.fill(data,(short)2);
        else for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++) {
            int floor=stepDown&&x>0?67:68;
            for(int y=65;y<=floor;y++)data[((y-65)*n+z+4)*n+x+4]=1;
            if((locked&&Math.abs(x)<=1&&Math.abs(z)<=1)||(centerColumn&&Math.abs(x)<=1&&z==0))
                for(int y=69;y<=72;y++)data[((y-65)*n+z+4)*n+x+4]=1;
        }
        return new EtherwarpWorldSnapshot(new Block(-4,65,-4),n,sy,n,data,List.of(Cell.AIR,Cell.SOLID,Cell.UNKNOWN),1);
    }
}
