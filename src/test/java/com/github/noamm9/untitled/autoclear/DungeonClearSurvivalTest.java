package com.github.noamm9.untitled.autoclear;

public final class DungeonClearSurvivalTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    public static void run() {
        check(!DungeonClearSurvival.impactUseful(0,1,true,false),"Healthy lone miniboss must not interrupt mage beams for RCM");
        check(!DungeonClearSurvival.impactUseful(0,.6,false,false),"Unavailable shield must not trigger a useless miniboss weapon swap");
        check(DungeonClearSurvival.impactUseful(1,1,false,false),"Surrounding ordinary mobs still need defensive blasts");
        check(DungeonClearSurvival.impactUseful(0,.6,true,false),"Ready shield remains available under miniboss pressure");
        check(!DungeonClearSurvival.impactUseful(2,.6,true,true),"Fel LCM rule remains in force");
        check(DungeonClearSurvival.emergencyAllowance(.67,false,true),"Hurt room-entry exposure must use response headroom before critical health");
        check(!DungeonClearSurvival.emergencyAllowance(.85,false,true),"Full-health travel retains ordinary headroom");
        check(!DungeonClearSurvival.emergencyAllowance(.67,false,false),"No exposure must not promote routine movement");
        check(DungeonClearSurvival.emergencyAllowance(1,true,false),"Close miniboss retains emergency priority");
        check(DungeonClearSurvival.emergencyAllowance(.39,false,false),"Critical health retains emergency priority");
        check(!DungeonClearSurvival.emergencyAllowance(Double.NaN,false,true),"Invalid health cannot authorize emergency allowance");
        check(DungeonClearSurvival.defense(1000,0,false,2,20,1,0),"Surrounding ordinary mobs must trigger defense even at full health");
        check(DungeonClearSurvival.defense(1000,0,false,1,5,1,0),"Close miniboss must trigger a defensive action");
        check(DungeonClearSurvival.defense(1000,0,false,1,20,.6,0),"Low health under nearby pressure must act before the 35% stop");
        check(DungeonClearSurvival.defense(1000,0,false,1,20,1,.1),"Recent damage must interrupt pursuit");
        check(!DungeonClearSurvival.defense(1000,0,true,4,2,.4,.2),"Never change weapons or cast during a pending teleport");
        check(!DungeonClearSurvival.defense(1000,900,false,4,2,.4,.2),"Defense must not spam an ability every tick");
        check(!DungeonClearSurvival.defense(1000,0,false,0,20,.6,.1),"No invented threats when room is empty");
        check(!DungeonClearSurvival.defense(1000,0,false,1,10,1,0),"Safe ranged combat should not spam defensive casts");
        System.out.println("Auto Clear survival priority: "+checks+" checks passed.");
    }
}
