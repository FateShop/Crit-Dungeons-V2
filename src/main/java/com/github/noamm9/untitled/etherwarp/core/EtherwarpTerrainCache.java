package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Session-scoped bounded section history. Snapshots retain immutable section references, not a dense bounding volume. */
public final class EtherwarpTerrainCache {
    private final int limit;
    private final LinkedHashMap<Block,EtherwarpWorldSnapshot> sections=new LinkedHashMap<>();
    private long revision;
    public EtherwarpTerrainCache(int limit){if(limit<1)throw new IllegalArgumentException();this.limit=limit;}
    public long revision(){return revision;}
    public int size(){return sections.size();}
    public boolean has(Block key){return sections.containsKey(key);}
    public void put(Block key,EtherwarpWorldSnapshot section){
        if(section.sizeX!=16||section.sizeY!=16||section.sizeZ!=16||!section.min.equals(new Block(key.x()*16,key.y()*16,key.z()*16)))throw new IllegalArgumentException("Expected aligned complete section");
        sections.put(key,section);
        if(sections.size()>limit){sections.remove(sections.keySet().iterator().next());revision++;}
    }
    public void invalidate(Block key){if(sections.remove(key)!=null)revision++;}
    public void invalidateChunk(int cx,int cz){if(sections.keySet().removeIf(k->k.x()==cx&&k.z()==cz))revision++;}
    public void clear(){sections.clear();revision++;}
    public EtherwarpWorldSnapshot snapshot(){return new EtherwarpWorldSnapshot(sections,revision);}
}
