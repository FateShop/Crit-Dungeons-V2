package com.github.noamm9.untitled.autoclear;

import java.util.*;

/** Deterministic BFS over discovered room topology, independent of block-ray planning. */
public final class ClearAllFrontier {
    public record Room(String id,boolean combat,boolean known,boolean cleared) {}
    public record Door(String id,String a,String b,boolean needsKey) {
        public Door(String id,String a,String b){this(id,a,b,false);}
    }
    public static boolean combatType(String type){return "NORMAL".equals(type)||"RARE".equals(type)||"CHAMPION".equals(type);}
    public enum Action { STEP, WAIT, COMPLETE }
    public record Result(Action action,String door,String next,int remaining,int total) {}
    private record Node(String room,String firstDoor,String firstRoom) {}
    public static Result next(String current,List<Room> rooms,List<Door> doors,Set<String> blocked,Set<String> crossed) {
        var free=search(current,rooms,doors.stream().filter(d->!d.needsKey()).toList(),blocked,crossed);
        return free.action()==Action.STEP?free:search(current,rooms,doors,blocked,crossed);
    }
    private static Result search(String current,List<Room> rooms,List<Door> doors,Set<String> blocked,Set<String> crossed) {
        var byId=new HashMap<String,Room>();rooms.forEach(r->byId.put(r.id(),r));
        int total=(int)rooms.stream().filter(r->r.known()&&r.combat()).count();
        int remaining=(int)rooms.stream().filter(r->r.known()&&r.combat()&&!r.cleared()).count();
        var ordered=new ArrayList<>(doors);ordered.sort(Comparator.comparing(Door::id));
        var queue=new ArrayDeque<Node>();var seen=new HashSet<String>();queue.add(new Node(current,null,null));seen.add(current);
        Result explore=null;
        while(!queue.isEmpty()) {
            var node=queue.removeFirst();var room=byId.get(node.room());
            if(node.firstDoor()!=null&&room!=null&&room.known()&&room.combat()&&!room.cleared())
                return new Result(Action.STEP,node.firstDoor(),node.firstRoom(),remaining,total);
            if(node.firstDoor()!=null&&room!=null&&!room.known()&&explore==null)
                explore=new Result(Action.STEP,node.firstDoor(),node.firstRoom(),remaining,total);
            for(var door:ordered) {
                if(!node.room().equals(door.a())&&!node.room().equals(door.b()))continue;
                String other=node.room().equals(door.a())?door.b():door.a();
                if(other!=null&&blocked.contains(other))continue;
                String firstDoor=node.firstDoor()==null?door.id():node.firstDoor();
                String firstRoom=node.firstDoor()==null?other:node.firstRoom();
                if(other==null) {
                    if(!crossed.contains(door.id())&&explore==null)explore=new Result(Action.STEP,firstDoor,firstRoom,remaining,total);
                    continue;
                }
                if(seen.add(other))queue.addLast(new Node(other,firstDoor,firstRoom));
            }
        }
        if(explore!=null)return explore;
        boolean unknown=rooms.stream().anyMatch(r->!r.known()&&!blocked.contains(r.id()));
        return new Result(remaining==0&&!unknown&&total>0?Action.COMPLETE:Action.WAIT,null,null,remaining,total);
    }
}
