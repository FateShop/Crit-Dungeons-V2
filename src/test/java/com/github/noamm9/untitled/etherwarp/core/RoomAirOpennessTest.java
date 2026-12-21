package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.Block;

public final class RoomAirOpennessTest {
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    private static int index(int x,int y,int z){return (y*11+z)*11+x;}
    public static void run() {
        byte[] cells=new byte[11*11*11];Arrays.fill(cells,(byte)1);
        Block min=new Block(-10,50,-20);
        var open=RoomAirOpenness.scan(min,11,11,11,cells,()->false);
        check(open.score(-5,55,-15)==1,"Complete five-block sphere and open plane should be green");
        check(open.score(-10,50,-20)<1,"Unknown outside capture must not score as open air");
        check(open.score(-11,55,-15)<0,"Outside footprint is not a candidate");
        Arrays.fill(cells,(byte)0);cells[index(5,5,5)]=cells[index(5,6,5)]=1;
        var shaft=RoomAirOpenness.scan(min,11,11,11,cells,()->false);
        check(shaft.score(-5,55,-15)>=0&&shaft.score(-5,55,-15)<.1,"Only two free cells must score red");
        check(shaft.score(-5,56,-15)<0,"Insufficient player headroom is not a candidate");
        for(int x=2;x<=8;x++)for(int z=2;z<=8;z++)if((x-5)*(x-5)+(z-5)*(z-5)<=9)
            cells[index(x,5,z)]=cells[index(x,6,z)]=1;
        var plane=RoomAirOpenness.scan(min,11,11,11,cells,()->false);
        check(plane.score(-5,55,-15)>shaft.score(-5,55,-15),"20+ same-level destinations improve score");
        check(open.score(-5,55,-15)>plane.score(-5,55,-15),"Open sphere beats two-block-high plane");
        Arrays.fill(cells,(byte)2);
        check(RoomAirOpenness.scan(min,11,11,11,cells,()->false).score(-5,55,-15)<0,"Unknown is never a valid point");
        byte[] copy=open.scores();copy[index(5,5,5)]=0;
        check(open.score(-5,55,-15)==1,"Published field must remain immutable");
        boolean stopped=false;try{RoomAirOpenness.scan(min,11,11,11,cells,()->true);}catch(java.util.concurrent.CancellationException expected){stopped=true;}
        check(stopped,"World changes must cancel a scan");
        boolean invalid=false;try{new RoomAirOpenness.Field(min,11,11,11,new byte[2]);}catch(IllegalArgumentException expected){invalid=true;}
        check(invalid,"Malformed persisted dimensions must be rejected");
        System.out.println("3D room air openness: 11 geometry, boundary, headroom, cancellation and immutability checks passed.");
    }
}
