package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.Block;

/** Local free-space quality, not proof of a usable teleport or a substitute for ground connectivity. */
public final class RoomAirOpenness {
    private RoomAirOpenness() {}
    public record Field(Block min,int sizeX,int sizeY,int sizeZ,byte[] scores) {
        public Field {
            validate(sizeX,sizeY,sizeZ,scores.length);
            for(byte score:scores)if(score < -1 || score > 100)throw new IllegalArgumentException("Invalid air score");
            scores=scores.clone();
        }
        @Override public byte[] scores(){return scores.clone();}
        public int size(){return scores.length;}
        public double score(int x,int y,int z) {
            x-=min.x();y-=min.y();z-=min.z();
            if(x<0||y<0||z<0||x>=sizeX||y>=sizeY||z>=sizeZ)return -1;
            return scores[(y*sizeZ+z)*sizeX+x]/100.0;
        }
    }
    private static void validate(int x,int y,int z,int length) {
        if(x<=0||y<=0||z<=0||(long)x*y*z!=length||length>8_000_000)
            throw new IllegalArgumentException("Invalid air volume");
    }
    private static boolean open(byte[] cells,int sx,int sy,int sz,int x,int y,int z) {
        return x>=0&&y>=0&&z>=0&&x<sx&&y<sy&&z<sz&&cells[(y*sz+z)*sx+x]==1;
    }
    private static boolean connection(byte[] cells,int sx,int sy,int sz,int x,int y,int z,int dx,int dz) {
        int steps=2*Math.max(Math.abs(dx),Math.abs(dz));
        for(int step=1;step<=steps;step++) {
            int px=(int)Math.floor(x+.5+dx*(double)step/steps);
            int pz=(int)Math.floor(z+.5+dz*(double)step/steps);
            if(!open(cells,sx,sy,sz,px,y,pz)||!open(cells,sx,sy,sz,px,y+1,pz))return false;
        }
        return true;
    }
    /** Occupancy: 1 = known empty collision volume; everything else is blocked/unknown. */
    public static Field scan(Block min,int sx,int sy,int sz,byte[] cells,BooleanSupplier canceled) {
        validate(sx,sy,sz,cells.length);
        List<int[]> sphere=new ArrayList<>(),plane=new ArrayList<>();
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++) {
            if(dx*dx+dz*dz<=9 && (dx!=0||dz!=0))plane.add(new int[]{dx,dz});
            for(int dy=-2;dy<=2;dy++)
                if(dx*dx+dy*dy+dz*dz<=6.25)sphere.add(new int[]{dx,dy,dz});
        }
        byte[] scores=new byte[cells.length];Arrays.fill(scores,(byte)-1);
        for(int y=0;y<sy;y++)for(int z=0;z<sz;z++) {
            if(canceled.getAsBoolean())throw new java.util.concurrent.CancellationException();
            for(int x=0;x<sx;x++) {
                if(!open(cells,sx,sy,sz,x,y,z)||!open(cells,sx,sy,sz,x,y+1,z))continue;
                int volume=0,neighbors=0;
                for(int[] d:sphere)if(open(cells,sx,sy,sz,x+d[0],y+d[1],z+d[2]))volume++;
                for(int[] d:plane)if(connection(cells,sx,sy,sz,x,y,z,d[0],d[1]))neighbors++;
                scores[(y*sz+z)*sx+x]=(byte)Math.round(100*(.7*volume/sphere.size()+.3*neighbors/plane.size()));
            }
        }
        return new Field(min,sx,sy,sz,scores);
    }
}
