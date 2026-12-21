package com.github.noamm9.untitled.dungeonmap;

import com.github.noamm9.untitled.autoclear.*;
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point;
import java.util.*;

public final class SecretRoutePolicyTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("Secret routes/recovery check "+checks);}
    public static void run() {
        check(SecretRoutePolicy.pickup(false,false,0)==SecretRoutePolicy.Result.WAIT);
        check(SecretRoutePolicy.pickup(false,false,9999)==SecretRoutePolicy.Result.WAIT);
        check(SecretRoutePolicy.pickup(false,false,10000)==SecretRoutePolicy.Result.FAILED);
        check(SecretRoutePolicy.pickup(true,false,0)==SecretRoutePolicy.Result.COMPLETE);
        check(SecretRoutePolicy.pickup(false,true,0)==SecretRoutePolicy.Result.COMPLETE);
        check(!SecretRoutePolicy.entireStackTaken(1,2)&&SecretRoutePolicy.entireStackTaken(2,2));
        check(!SecretRoutePolicy.entireStackTaken(0,0));
        check(!SecretRoutePolicy.interaction(false,false,true));
        check(!SecretRoutePolicy.interaction(false,true,false));
        check(SecretRoutePolicy.interaction(false,true,true));
        check(SecretRoutePolicy.interaction(true,false,false));
        check(HotbarBindingPolicy.destination(9,Map.of(9,36))==0);
        check(HotbarBindingPolicy.destination(35,Map.of(35,44))==8);
        check(HotbarBindingPolicy.destination(9,Map.of(10,36))==-1);
        check(HotbarBindingPolicy.destination(8,Map.of(8,36))==-1);
        check(HotbarBindingPolicy.destination(36,Map.of(36,9))==-1);
        check(HotbarBindingPolicy.destination(9,Map.of(9,45))==-1);
        check(HotbarBindingPolicy.destination(9,Map.of(9,35))==-1);
        check(com.github.noamm9.untitled.etherwarp.core.AutomationTrafficBudget.menuTransitionReady(0,Long.MIN_VALUE));
        check(!com.github.noamm9.untitled.etherwarp.core.AutomationTrafficBudget.menuTransitionReady(1049,1000));
        check(com.github.noamm9.untitled.etherwarp.core.AutomationTrafficBudget.menuTransitionReady(1050,1000));
        check(!HealthRecoveryPolicy.yieldToLcm(true,1,249,500,false));
        check(HealthRecoveryPolicy.yieldToLcm(true,1,250,500,false));
        check(HealthRecoveryPolicy.yieldToLcm(true,0,0,1000,false));
        check(!HealthRecoveryPolicy.yieldToLcm(true,0,0,5000,true));
        check(!HealthRecoveryPolicy.yieldToLcm(false,5,1000,5000,false));
        check(HealthRecoveryPolicy.combatWindow(3999,4000)&&!HealthRecoveryPolicy.combatWindow(4000,4000));
        check(HealthRecoveryPolicy.retreatUseful(2,8,7));
        check(!HealthRecoveryPolicy.retreatUseful(2,3,7));
        check(!HealthRecoveryPolicy.retreatUseful(8,8,7));
        check(!HealthRecoveryPolicy.retreatUseful(2,8,0));
        check(!HealthRecoveryPolicy.retreatUseful(2,Double.NaN,7));
        var shield=new WitherShieldCooldown();
        check(shield.ready(0));shield.castAttempt(0);
        check(!shield.ready(4999)&&shield.remaining(4999)==1);
        shield.castAttempt(1000);check(shield.ready(5000));
        shield.castAttempt(5000);check(!shield.ready(9999));
        shield.reset();check(shield.ready(5001));
        check(!HealthRecoveryPolicy.turnFinished(1,499,1000));
        check(HealthRecoveryPolicy.turnFinished(1,500,1000));
        check(!HealthRecoveryPolicy.turnFinished(0,0,1500));
        check(!HealthRecoveryPolicy.turnFinished(0,0,20000));
        check(HealthRecoveryPolicy.needed(13f,40f,35));
        check(!HealthRecoveryPolicy.needed(14f,40f,35));
        check(!HealthRecoveryPolicy.needed(0f,40f,35));
        check(!HealthRecoveryPolicy.recovered(24f,40f,35)&&HealthRecoveryPolicy.recovered(26f,40f,35));
        check(!HealthRecoveryPolicy.recovered(36f,40f,80)&&HealthRecoveryPolicy.recovered(38f,40f,80));
        check(!HealthRecoveryPolicy.mayCast(4999,0,false,true,true));
        check(HealthRecoveryPolicy.mayCast(5000,0,false,true,true));
        check(!HealthRecoveryPolicy.mayCast(5000,0,true,true,true));
        check(!HealthRecoveryPolicy.mayCast(5000,0,false,false,true));
        check(!HealthRecoveryPolicy.mayCast(5000,0,false,true,false));
        check(DungeonClearPolicy.felName("§c✯ Fel 100k❤"));
        check(DungeonClearPolicy.felName("Fels"));
        check(!DungeonClearPolicy.felName("Selfcare Zombie"));
        check(!DungeonClearPolicy.minibossName("Fel"));
        check(DungeonClearPolicy.decide(10,true,true,5,11,3)==DungeonClearPolicy.Action.MAGE_BEAM);
        var old=RoomTargetData.read("{\"version\":1,\"rooms\":{\"room\":[{\"point\":[1,68.5,2],\"block\":\"minecraft:stone\"}]}}");
        check(old.get("room").getFirst().steps().isEmpty());
        var route=List.of(new RoomTargetData.Step(RoomTargetData.Kind.BREAK,new Point(1,68.5,3),"minecraft:stone"),
            new RoomTargetData.Step(RoomTargetData.Kind.INTERACT,new Point(2,69.5,3),"minecraft:chest"),
            new RoomTargetData.Step(RoomTargetData.Kind.PICKUP,new Point(2,69.5,4),"Decoy"));
        var target=old.get("room").getFirst();
        var upgraded=Map.of("room",List.of(new RoomTargetData.Target(target.point(),target.block(),route)));
        check(RoomTargetData.read(RoomTargetData.write(upgraded)).equals(upgraded));
        check(RoomTargetData.read(RoomTargetData.write(upgraded)).get("room").getFirst().steps().get(1).kind()==RoomTargetData.Kind.INTERACT);
        try {new RoomTargetData.Target(target.point(),target.block(),Collections.nCopies(65,route.getFirst()));throw new AssertionError("Unbounded route accepted");}catch(IllegalArgumentException expected){checks++;}
        System.out.println("Secret route / inventory / healing / Fel policies: "+checks+" checks passed");
    }
}
