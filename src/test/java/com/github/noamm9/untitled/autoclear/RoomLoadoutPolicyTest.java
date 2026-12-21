package com.github.noamm9.untitled.autoclear;

public final class RoomLoadoutPolicyTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError("Room loadout policy failed");}
    public static void run() {
        check(RoomLoadoutPolicy.switchForRevealedMini(true,true,false,false));
        check(!RoomLoadoutPolicy.switchForRevealedMini(false,true,false,false));
        check(!RoomLoadoutPolicy.switchForRevealedMini(true,false,false,false));
        check(!RoomLoadoutPolicy.switchForRevealedMini(true,true,true,false));
        check(!RoomLoadoutPolicy.switchForRevealedMini(true,true,false,true));
        check(RoomLoadoutPolicy.slot(true,true,true,true,1,3)==1);
        check(RoomLoadoutPolicy.slot(true,false,true,true,1,3)==3);
        check(RoomLoadoutPolicy.slot(false,true,true,true,1,3)==0);
        check(RoomLoadoutPolicy.slot(false,false,true,true,1,3)==0);
        check(RoomLoadoutPolicy.slot(true,true,false,true,1,3)==0);
        check(RoomLoadoutPolicy.slot(true,false,true,false,1,3)==0);
        check(RoomLoadoutPolicy.slot(true,true,true,false,9,2)==9);
        check(RoomLoadoutPolicy.slot(true,false,false,true,1,9)==9);
        check(RoomLoadoutPolicy.slot(true,true,false,false,1,3)==0);
        boolean rejected=false;try{RoomLoadoutPolicy.slot(true,true,true,true,0,10);}catch(IllegalArgumentException e){rejected=true;}
        check(rejected);
        System.out.println("Room loadouts: LCM/RCM selection, independent toggles, special-room skips and slot-bound checks passed");
    }
}
