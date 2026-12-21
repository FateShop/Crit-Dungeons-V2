package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Physical doorway probe. A map's WITHER label does not mean a key is needed on an already open Fairy entrance. */
public final class DungeonDoorPassage {
    public enum State { OPEN, BLOCKED, UNKNOWN }
    /** A swept walking body is more restrictive than Etherwarp's validated ray and landing. */
    public static boolean tryUnkeyedRoute(State physical,boolean keyedBlocks,long elapsedMillis) {
        return physical==State.BLOCKED&&!keyedBlocks&&elapsedMillis>=300;
    }
    /** Entrance gate opens automatically. Stale map metadata is not proof it is already passable. */
    public static boolean waitForEntrance(boolean entrance,State physical,boolean keyedBlocks,long elapsedMillis) {
        return entrance&&!keyedBlocks&&physical!=State.OPEN&&elapsedMillis>=0&&elapsedMillis<10000;
    }
    public static State probe(EtherwarpWorldSnapshot world,int x,int z,boolean alongX,double width,double height) {
        var feetLevels=new TreeSet<Double>();boolean unknown=false;
        for(int side:new int[]{-2,0,2})for(int y=65;y<=69;y++) {
            var block=new Block(x+(alongX?side:0),y,z+(alongX?0:side));var cell=world.get(block);
            if(!cell.known()){unknown=true;continue;}
            for(var box:cell.collision())if(box.x0()<=.5&&box.x1()>=.5&&box.z0()<=.5&&box.z1()>=.5) {
                double feet=y+box.y1();if(feet>=67&&feet<=70)feetLevels.add(feet);
            }
        }
        double half=width/2;
        for(double feet:feetLevels)for(int lateral:new int[]{0,-1,1}) {
            double cx=x+.5+(alongX?0:lateral),cz=z+.5+(alongX?lateral:0);
            var body=new Box(cx-half-(alongX?1.5:0),feet+.001,cz-half-(alongX?0:1.5),
                cx+half+(alongX?1.5:0),feet+height-.001,cz+half+(alongX?0:1.5));
            boolean blocked=false,missing=false;
            for(int bx=(int)Math.floor(body.x0());bx<Math.ceil(body.x1());bx++)
                for(int by=(int)Math.floor(body.y0());by<Math.ceil(body.y1());by++)
                    for(int bz=(int)Math.floor(body.z0());bz<Math.ceil(body.z1());bz++) {
                        var pos=new Block(bx,by,bz);var cell=world.get(pos);
                        if(!cell.known()){missing=true;continue;}
                        for(var collision:cell.collision())if(collision.move(pos.origin()).overlaps(body))blocked=true;
                    }
            if(!blocked&&!missing)return State.OPEN;
            unknown|=missing;
        }
        return unknown?State.UNKNOWN:State.BLOCKED;
    }
}
