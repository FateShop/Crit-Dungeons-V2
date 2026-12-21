package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Immutable, palette-compressed captured region. Unknown is never interpreted as air. */
public final class EtherwarpWorldSnapshot {
    public record Cell(boolean known, boolean passable, boolean clearanceBlocked, List<Box> collision, List<Box> outline, boolean carpet, boolean slime) {
        public Cell(boolean known,boolean passable,boolean clearanceBlocked,List<Box> collision,List<Box> outline) {
            this(known,passable,clearanceBlocked,collision,outline,false,false);
        }
        public Cell(boolean known,boolean passable,boolean clearanceBlocked,List<Box> collision,List<Box> outline,boolean carpet) {
            this(known,passable,clearanceBlocked,collision,outline,carpet,false);
        }
        public Cell { collision=List.copyOf(collision); outline=List.copyOf(outline); }
        public static final Cell UNKNOWN=new Cell(false,true,true,List.of(),List.of());
        public static final Cell AIR=new Cell(true,true,false,List.of(),List.of());
        public static final Cell SOLID=new Cell(true,false,true,List.of(Box.FULL),List.of(Box.FULL));
    }
    public final Block min;
    public final int sizeX,sizeY,sizeZ;
    public final long revision;
    private final short[] cells;
    private final List<Cell> palette;
    private final Map<Block,EtherwarpWorldSnapshot> sections;
    private transient Set<Block> openings=Set.of();
    private List<Box> landingExclusions=List.of();
    private EtherwarpWorldSnapshot(EtherwarpWorldSnapshot source,List<Box> exclusions) {
        min=source.min;sizeX=source.sizeX;sizeY=source.sizeY;sizeZ=source.sizeZ;revision=source.revision;
        cells=source.cells;palette=source.palette;sections=source.sections;
        openings=source.openings;landingExclusions=List.copyOf(exclusions);
    }
    /** Dynamic entity exclusions share immutable terrain without polluting persistent block captures. */
    public EtherwarpWorldSnapshot withLandingExclusions(List<Box> exclusions) {
        return new EtherwarpWorldSnapshot(this,exclusions);
    }
    public EtherwarpWorldSnapshot withPlannedOpenings(Set<Block> blocks) {
        var copy=new EtherwarpWorldSnapshot(this,landingExclusions);
        copy.openings=Set.copyOf(blocks);
        return copy;
    }
    public boolean landingExcluded(Box body) { return landingExclusions.stream().anyMatch(body::overlaps); }
    public List<Box> landingExclusions(){return landingExclusions;}
    public EtherwarpWorldSnapshot(Block min,int sx,int sy,int sz,short[] cells,List<Cell> palette,long revision) {
        if((long)sx*sy*sz!=cells.length) throw new IllegalArgumentException("Invalid snapshot dimensions");
        this.min=min;sizeX=sx;sizeY=sy;sizeZ=sz;this.cells=cells.clone();this.palette=List.copyOf(palette);this.revision=revision;sections=null;
    }
    public EtherwarpWorldSnapshot(Map<Block,EtherwarpWorldSnapshot> sections,long revision) {
        this.sections=Map.copyOf(sections);this.revision=revision;cells=null;palette=List.of();
        int x0=0,y0=0,z0=0,x1=0,y1=0,z1=0;boolean first=true;
        for(var s:sections.values()){
            if(first){x0=s.min.x();y0=s.min.y();z0=s.min.z();x1=x0+s.sizeX;y1=y0+s.sizeY;z1=z0+s.sizeZ;first=false;}
            x0=Math.min(x0,s.min.x());y0=Math.min(y0,s.min.y());z0=Math.min(z0,s.min.z());
            x1=Math.max(x1,s.min.x()+s.sizeX);y1=Math.max(y1,s.min.y()+s.sizeY);z1=Math.max(z1,s.min.z()+s.sizeZ);
        }
        min=new Block(x0,y0,z0);sizeX=x1-x0;sizeY=y1-y0;sizeZ=z1-z0;
    }
    public static Block sectionKey(Block p){return new Block(Math.floorDiv(p.x(),16),Math.floorDiv(p.y(),16),Math.floorDiv(p.z(),16));}
    public boolean contains(Block p) { return p.x()>=min.x()&&p.y()>=min.y()&&p.z()>=min.z()&&p.x()<min.x()+sizeX&&p.y()<min.y()+sizeY&&p.z()<min.z()+sizeZ; }
    public Cell get(Block p) {
        if(openings!=null && openings.contains(p))return Cell.AIR;
        if(sections!=null){var section=sections.get(sectionKey(p));return section==null?Cell.UNKNOWN:section.get(p);}
        return contains(p)?palette.get(Short.toUnsignedInt(cells[((p.y()-min.y())*sizeZ+p.z()-min.z())*sizeX+p.x()-min.x()])):Cell.UNKNOWN;
    }
    public int cellCount() { return sections==null?cells.length:sections.values().stream().mapToInt(EtherwarpWorldSnapshot::cellCount).sum(); }
    public Object sectionIdentity(Block key){return sections==null?(contains(new Block(key.x()*16,key.y()*16,key.z()*16))?this:null):sections.get(key);}
}
