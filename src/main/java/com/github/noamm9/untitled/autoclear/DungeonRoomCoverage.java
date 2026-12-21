package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;
import com.github.noamm9.untitled.dungeonmap.DungeonRoomLandingSelector.Column;

/** Union of actual room sections, not their bounding rectangle. No 1x1 or fixed room-length assumption. */
public final class DungeonRoomCoverage {
    public record Section(int x,int z) {}
    public static List<Column> columns(Collection<Section> sections) {
        var result=new LinkedHashSet<Column>();
        for(var s:sections)for(int x=s.x()-15;x<=s.x()+15;x++)for(int z=s.z()-15;z<=s.z()+15;z++)result.add(new Column(x,z));
        var set=new HashSet<>(sections);
        for(var a:sections) {
            if(set.contains(new Section(a.x()+32,a.z())))for(int z=a.z()-15;z<=a.z()+15;z++)result.add(new Column(a.x()+16,z));
            if(set.contains(new Section(a.x(),a.z()+32)))for(int x=a.x()-15;x<=a.x()+15;x++)result.add(new Column(x,a.z()+16));
            if(set.contains(new Section(a.x()+32,a.z()))&&set.contains(new Section(a.x(),a.z()+32))&&set.contains(new Section(a.x()+32,a.z()+32)))
                result.add(new Column(a.x()+16,a.z()+16));
        }
        return List.copyOf(result);
    }
    private static int section(Vec p,List<Section> sections) {
        for(int i=0;i<sections.size();i++){var s=sections.get(i);if(p.x()>=s.x()-15&&p.x()<s.x()+16&&p.z()>=s.z()-15&&p.z()<s.z()+16)return i;}
        return -1;
    }
    public static Vec choose(Collection<Vec> candidates,List<Vec> visited,Vec source,List<Section> sections) {
        return ordered(candidates,visited,source,sections,1).stream().findFirst().orElse(null);
    }
    public static List<Vec> ordered(Collection<Vec> candidates,List<Vec> visited,Vec source,List<Section> sections,int limit) {
        return ordered(candidates,visited,List.of(),source,sections,limit);
    }
    public static List<Vec> ordered(Collection<Vec> candidates,List<Vec> visited,List<Vec> attempted,Vec source,List<Section> sections,int limit) {
        record Ranked(Vec point,long sectionVisits,long areaVisits,long floorVisits,double distance) {}
        var ranked=new ArrayList<Ranked>();
        for(Vec p:candidates) {
            int part=section(p,sections);if(part<0)continue;
            boolean covered=false;long sectionCount=0,areaCount=0,floorCount=0;
            for(Vec v:visited) {
                double horizontal=Math.hypot(v.x()-p.x(),v.z()-p.z());
                if(horizontal<6&&Math.abs(v.y()-p.y())<=3.25){covered=true;break;}
                if(section(v,sections)==part)sectionCount++;
                if(horizontal<12)areaCount++;
                if(section(v,sections)==part&&Math.abs(v.y()-p.y())<3)floorCount++;
            }
            for(Vec v:attempted) {
                if(section(v,sections)==part)sectionCount++;
                if(Math.hypot(v.x()-p.x(),v.z()-p.z())<12)areaCount++;
            }
            if(!covered)ranked.add(new Ranked(p,sectionCount,areaCount,floorCount,source.distance(p)+Math.abs(source.y()-p.y())*.5));
        }
        // Explore untouched room sections and horizontal areas before revisiting the same column at another height.
        ranked.sort(Comparator.comparingLong(Ranked::sectionVisits).thenComparingLong(Ranked::areaVisits)
            .thenComparingLong(Ranked::floorVisits).thenComparingDouble(Ranked::distance));
        return ranked.stream().limit(limit).map(Ranked::point).toList();
    }
    public static long timeout(long perSectionMillis,int sections) {
        return Math.min(900_000,perSectionMillis*Math.max(1,sections));
    }
}
