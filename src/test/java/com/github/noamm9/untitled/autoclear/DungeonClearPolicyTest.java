package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;
import static com.github.noamm9.untitled.autoclear.DungeonClearPolicy.*;

public final class DungeonClearPolicyTest {
    private static int assertions;
    private static void check(boolean value) { if (!value) throw new AssertionError("Auto Clear assertion " + (assertions + 1)); assertions++; }
    public static void main(String[] args) {
        check(!pursuable(false,8,true,false));
        check(pursuable(false,8,true,true));
        check(pursuable(true,40,true,false));
        check(pursuable(false,4,false,false));
        check(!retryApproach(100,1000,0,16));
        check(retryApproach(1000,1000,0,16));
        check(retryApproach(100,1000,4,16));
        check(!retryApproach(100,1000,3.99,6.01));
        check(retryApproach(100,1000,0,6));
        check(java.util.Arrays.stream(landingFloorYs(69,79)).anyMatch(y->y==68));
        check(java.util.Arrays.stream(landingFloorYs(69,79)).anyMatch(y->y==78));
        check(landingFloorYs(69,200).length<=10);
        check(landingFloorYs(Double.NaN,79).length==0);
        check(stagingLandingUseful(Math.sqrt(541),16,8,8));
        check(!stagingLandingUseful(23,22,8,8));
        check(!stagingLandingUseful(23,5,20,8));
        check(!stagingLandingUseful(23,15,1,8));
        BloodRushTimingsTest.run();
        DoorLeapPolicyTest.run();
        DungeonImpactControllerTest.run();
        BeamAimLeaseTest.run();
        DungeonRoomSearchPolicyTest.run();
        DungeonRoomCoverageTest.run();
        DungeonDoorPassageTest.run();
        DungeonBloodFrontierTest.run();
        ClearAllFrontierTest.run();
        DungeonClearSurvivalTest.run();
        DungeonOpenerControllerTest.run();
        MinibossIceControllerTest.run();
        RoomLoadoutPolicyTest.run();
        check(pursuable(true,40));
        check(pursuable(false,5));
        check(!pursuable(false,5.001));
        check(!pursuable(false,40));
        check(!pursuable(true,Double.NaN));
        check(!pursuable(true,-1));
        check(rangedThreatName("Crypt Dreadlord"));
        check(defensiveNpcName("Crypt Souleater"));
        check(!defensiveNpcName("Mort"));
        check(pursuable(false,10,true));
        check(!pursuable(false,13,true));
        check(!pursuable(false,10,false));
        check(escapeLandingUseful(4,7));
        check(escapeLandingUseful(4,16));
        check(!escapeLandingUseful(4,5.9));
        check(!escapeLandingUseful(7,8));
        check(!escapeLandingUseful(4,18.1));
        check(!escapeLandingUseful(Double.NaN,10));
        Object room = new Object(), adjacent = new Object();
        var targets = List.of(new Target(1,new Vec(1,0,0),false,adjacent,true),
            new Target(2,new Vec(2,0,0),false,room,false), new Target(3,new Vec(5,0,0),false,room,true),
            new Target(4,new Vec(0,8,0),true,room,true));
        check(nearest(targets,new Vec(0,0,0),room).id()==3);
        check(nearest(targets,new Vec(0,0,0),null)==null);
        check(nearest(List.of(),new Vec(0,0,0),room)==null);
        check(decide(5,false,true,5,10,2)==Action.HYPERION);
        check(decide(5.001,false,true,5,10,2)==Action.APPROACH);
        check(decide(4,false,false,5,10,2)==Action.APPROACH);
        check(decide(4,false,true,3,10,2)==Action.APPROACH);
        check(decide(10,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(7.999,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(8,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(12,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(12.001,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(15,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(15.001,true,true,5,10,2)==Action.APPROACH);
        check(decide(7.499,true,true,5,10,2)==Action.RETREAT);
        // Distances recorded during the Shadow Assassin teleport/weapon-switch loop.
        for(double distance:List.of(7.823859960951936,7.994605032031951,7.85973515340097,8.01,10.5,12.0))
            check(decide(distance,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(7.5,true,true,5,10,2)==Action.MAGE_BEAM);
        check(decide(5,true,true,5,10,2)==Action.RETREAT);
        check(decide(7.8,true,false,5,10,2)==Action.REPOSITION);
        check(!retreatLandingUseful(7.4,8.2,10));
        check(!retreatLandingUseful(7.4,9.8,10));
        check(retreatLandingUseful(7.4,11,10));
        check(!retreatLandingUseful(7.4,16,10));
        check(decide(10,true,false,5,10,2)==Action.REPOSITION);
        check(decide(Double.NaN,true,true,5,10,2)==Action.REPOSITION);
        check(decide(15.01,true,true,5,15,5)==Action.APPROACH);
        check(starredTag("§6✯ Zombie §c100❤"));
        check(!starredTag("✯ Zombie 0❤"));
        check(!starredTag("✯ Zombie 0.0❤"));
        check(!starredTag("Zombie 100❤"));
        check(healthTag("Crypt Dreadlord 100❤"));
        check(!healthTag("Crypt Dreadlord 0❤"));
        check(!healthTag("Mort"));
        check(nametagOffset("§6✯ Withermancer 100❤")==3);
        check(nametagOffset("✯ Zombie 100❤")==1);
        check(minibossName("§cShadow Assassin"));
        check(!minibossName("Player Named Shadow Assassin"));
        check(!ready(1000,900,900,250));
        check(ready(1000,0,975,250)); // Swap ordering is enforced by client ticks, not wall-clock waits.
        check(ready(1000,750,950,250));
        check(!ready(500,750,0,250));
        // Regression: initial retreat used to cancel itself before a prepared hop could execute.
        check(!replacePlanningGoal(true,false,Action.RETREAT));
        check(!replacePlanningGoal(true,true,Action.RETREAT));
        check(!replacePlanningGoal(true,true,Action.HYPERION));
        check(replacePlanningGoal(false,true,Action.APPROACH));
        check(replacePlanningGoal(false,false,Action.HYPERION));
        check(replacePlanningGoal(false,false,Action.MAGE_BEAM));
        check(!replacePlanningGoal(false,false,Action.APPROACH));
        System.out.println("Dungeon Auto Clear policy: " + assertions + " checks passed.");
    }
}
