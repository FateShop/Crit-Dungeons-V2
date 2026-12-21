package com.github.noamm9.untitled.dungeonmap;

import com.google.gson.*;
import java.util.*;
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point;

/** Versioned room-layout data, persisted through the addon's existing Noamm setting. */
public final class RoomTargetData {
    public enum Kind { MOVE, BREAK, INTERACT, PICKUP }
    public record Step(Kind kind,Point point,String value) {
        public Step {
            if(kind==null||point==null||!point.finite()||Math.abs(point.x())>4096||Math.abs(point.y())>4096||Math.abs(point.z())>4096||value==null)
                throw new IllegalArgumentException("Invalid secret-route step");
            if(kind!=Kind.PICKUP&&!value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("Invalid step block ID");
            if(value.length()>200)throw new IllegalArgumentException("Invalid step identity");
        }
    }
    public record Target(Point point,String block,List<Step> steps) {
        public Target(Point point,String block){this(point,block,List.of());}
        public Target {
            steps=List.copyOf(steps);
            if(steps.size()>64)throw new IllegalArgumentException("A target supports up to 64 route steps");
            if(point==null||!point.finite()||Math.abs(point.x())>4096||Math.abs(point.y())>4096||Math.abs(point.z())>4096
                    ||block==null||!block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("Invalid saved room target");
        }
    }
    public static Map<String,List<Target>> read(String text) {
        if(text==null||text.isBlank())return Map.of();
        var root=JsonParser.parseString(text).getAsJsonObject();
        if(root.get("version").getAsInt()<1||root.get("version").getAsInt()>2)throw new IllegalArgumentException("Unsupported room target data version");
        var rooms=root.getAsJsonObject("rooms");
        if(rooms.size()>512)throw new IllegalArgumentException("Too many saved layouts");
        var result=new LinkedHashMap<String,List<Target>>();
        for(var entry:rooms.entrySet()) {
            if(entry.getKey().isBlank())throw new IllegalArgumentException("Missing room layout identity");
            var rows=entry.getValue().getAsJsonArray();
            if(rows.size()>32)throw new IllegalArgumentException("Too many targets in one room");
            var list=new ArrayList<Target>();
            for(var row:rows) {
                var item=row.getAsJsonObject();var pos=item.getAsJsonArray("point");
                if(pos.size()!=3)throw new IllegalArgumentException("Invalid target coordinates");
                var steps=new ArrayList<Step>();
                if(item.has("steps"))for(var raw:item.getAsJsonArray("steps")) {
                    var step=raw.getAsJsonObject();var xyz=step.getAsJsonArray("point");
                    if(xyz.size()!=3)throw new IllegalArgumentException("Invalid route coordinates");
                    steps.add(new Step(Kind.valueOf(step.get("kind").getAsString()),new Point(xyz.get(0).getAsDouble(),xyz.get(1).getAsDouble(),xyz.get(2).getAsDouble()),step.get("value").getAsString()));
                    if(steps.size()>64)throw new IllegalArgumentException("Too many secret-route steps");
                }
                list.add(new Target(new Point(pos.get(0).getAsDouble(),pos.get(1).getAsDouble(),pos.get(2).getAsDouble()),item.get("block").getAsString(),steps));
            }
            result.put(entry.getKey(),List.copyOf(list));
        }
        return Collections.unmodifiableMap(result);
    }
    public static String write(Map<String,List<Target>> data) {
        var root=new JsonObject();root.addProperty("version",2);var rooms=new JsonObject();
        data.forEach((key,targets)->{
            var rows=new JsonArray();
            targets.forEach(target->{var row=new JsonObject();var point=new JsonArray();
                point.add(target.point.x());point.add(target.point.y());point.add(target.point.z());
                row.add("point",point);row.addProperty("block",target.block);
                var steps=new JsonArray();
                for(var step:target.steps) {
                    var entry=new JsonObject();entry.addProperty("kind",step.kind.name());var pos=new JsonArray();
                    pos.add(step.point.x());pos.add(step.point.y());pos.add(step.point.z());entry.add("point",pos);entry.addProperty("value",step.value);steps.add(entry);
                }
                row.add("steps",steps);rows.add(row);});
            rooms.add(key,rows);
        });
        root.add("rooms",rooms);String text=root.toString();read(text);return text;
    }
}
