package com.github.noamm9.untitled.autoclear;

import java.util.*;

/** Searches only the discovered room topology for the next key-door frontier, never requires Blood. */
public final class DungeonBloodFrontier {
    public record Door(String id,String a,String b,boolean keyDoor) {}
    public record Step(String door,String nextRoom,boolean frontier) {}
    private record Node(String room,List<Step> path) {}
    public static Step next(String current,List<Door> doors,Set<String> crossed,Set<String> visited,Set<String> blockedRooms) {
        var queue=new ArrayDeque<Node>();var seen=new HashSet<String>();
        queue.add(new Node(current,List.of()));seen.add(current);
        Step exploration=null;
        while(!queue.isEmpty()) {
            var node=queue.removeFirst();
            for(var door:doors) {
                if(!node.room().equals(door.a())&&!node.room().equals(door.b()))continue;
                String other=node.room().equals(door.a())?door.b():door.a();
                if(other!=null&&blockedRooms.contains(other))continue;
                var step=new Step(door.id(),other,true);
                Step first=node.path().isEmpty()?step:node.path().getFirst();
                if(door.keyDoor()&&!crossed.contains(door.id())&&(other==null||!visited.contains(other)))return first;
                if(exploration==null&&!crossed.contains(door.id())&&(other==null||!visited.contains(other)))exploration=first;
                if(other==null||door.keyDoor()&&!crossed.contains(door.id())||!seen.add(other))continue;
                var path=new ArrayList<>(node.path());path.add(new Step(door.id(),other,false));
                queue.addLast(new Node(other,path));
            }
        }
        return exploration;
    }
}
