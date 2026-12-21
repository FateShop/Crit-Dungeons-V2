package com.github.noamm9.untitled.dungeonmap;

import java.util.*;

/** Geometry and gesture routing are independent of Minecraft and the renderer. */
public final class DungeonMapLayout {
    public enum Gesture {
        LEFT("Left click"), SHIFT_LEFT("Shift + left click"), CTRL_LEFT("Ctrl + left click");
        public final String label;
        Gesture(String label){this.label=label;}
        public static Gesture resolve(int button,boolean shift,boolean ctrl,boolean alt) {
            if(button!=0||alt)return null;
            return ctrl?CTRL_LEFT:shift?SHIFT_LEFT:LEFT;
        }
    }
    public record Cell(int column,int row,String roomId,boolean selectable) {
        public Cell { if(column<0||column>10||row<0||row>10)throw new IllegalArgumentException("Invalid dungeon cell"); }
    }
    public record Point(double x,double y) {}
    public record Rect(double x,double y,double width,double height) {
        public boolean contains(double px,double py){return px>=x&&py>=y&&px<x+width&&py<y+height;}
    }
    private final double x,y,room,gap;
    private final List<Cell> cells;
    public DungeonMapLayout(double x,double y,double room,double gap,List<Cell> cells) {
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(room)||!Double.isFinite(gap)||room<=0||gap<=0)
            throw new IllegalArgumentException("Invalid map geometry");
        this.x=x;this.y=y;this.room=room;this.gap=gap;this.cells=List.copyOf(cells);
    }
    public double size(){return 6*room+5*gap;}
    private double offset(int index){return (index/2)*(room+gap)+(index%2)*room;}
    public Rect bounds(Cell cell){return new Rect(x+offset(cell.column),y+offset(cell.row),cell.column%2==0?room:gap,cell.row%2==0?room:gap);}
    public Cell hit(double px,double py) {
        if(!Double.isFinite(px)||!Double.isFinite(py))return null;
        for(Cell cell:cells)if(cell.selectable&&cell.roomId!=null&&bounds(cell).contains(px,py))return cell;
        return null;
    }
    /** Noamm's 30-block room interior and 2-block connector are projected with matching visual widths. */
    private double projectAxis(double world,double firstRoomCenter) {
        double index=Math.floor((world-firstRoomCenter+15)/32);
        double local=world-(firstRoomCenter-15+index*32);
        return index*(room+gap)+(local<=30?local/30*room:room+(local-30)/2*gap);
    }
    public Point projectWorld(double worldX,double worldZ,double firstCenterX,double firstCenterZ) {
        return new Point(x+projectAxis(worldX,firstCenterX),y+projectAxis(worldZ,firstCenterZ));
    }
}
