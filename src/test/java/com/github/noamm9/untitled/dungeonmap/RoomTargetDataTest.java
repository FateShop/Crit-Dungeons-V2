package com.github.noamm9.untitled.dungeonmap;

import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point;
import java.util.*;

public final class RoomTargetDataTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("Room target persistence/rotation failed");}
    private static void reject(String text){try {RoomTargetData.read(text);throw new AssertionError("Malformed targets accepted");}catch(RuntimeException expected){checks++;}}
    public static void run() {
        check(RoomTargetData.read("").isEmpty());
        var first=new RoomTargetData.Target(new Point(3,68.5,-4),"minecraft:stone");
        var second=new RoomTargetData.Target(new Point(-6,70.5,11),"minecraft:oak_planks");
        var data=new LinkedHashMap<String,List<RoomTargetData.Target>>();
        data.put("Duncan|1x1|core-a",List.of(first,second));data.put("Rails|1x2|core-b",List.of(second));
        var decoded=RoomTargetData.read(RoomTargetData.write(data));
        check(decoded.equals(data));
        check(decoded.get("Duncan|1x1|core-a").get(0).equals(first));
        check(decoded.get("Duncan|1x1|core-a").get(1).equals(second));
        check(!decoded.containsKey("Duncan|1x1|different-core"));
        for(int rotation:new int[]{0,90,180,270}) {
            var local=new Point(14.5,68.5,-23.5).relativeToBlockOrigin(-16,-32,90);
            var world=local.worldFromBlockOrigin(64,96,rotation);
            var again=world.relativeToBlockOrigin(64,96,rotation);
            check(again.equals(local));
            check(Math.abs(world.x()-Math.floor(world.x())-.5)<1e-8&&Math.abs(world.z()-Math.floor(world.z())-.5)<1e-8);
        }
        reject("{\"version\":3,\"rooms\":{}}");
        reject("{\"version\":1,\"rooms\":{\"a\":[{\"point\":[1,2],\"block\":\"minecraft:stone\"}]}}");
        reject("{\"version\":1,\"rooms\":{\"a\":[{\"point\":[1,2,3],\"block\":\"broken id\"}]}}");
        reject("{\"version\":1,\"rooms\":{\"a\":[{\"point\":[\"NaN\",2,3],\"block\":\"minecraft:stone\"}]}}");
        reject("{\"version\":1,\"rooms\":{\"a\":[{\"point\":[99999,2,3],\"block\":\"minecraft:stone\"}]}}");
        try {RoomTargetData.write(Map.of("a",Collections.nCopies(33,first)));throw new AssertionError("Unbounded targets accepted");}catch(IllegalArgumentException expected){checks++;}
        System.out.println("Saved room targets: "+checks+" persistence, order, layout isolation, rotation and malformed-data checks passed");
    }
}
