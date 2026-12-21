package com.github.noamm9.untitled.autoclear;

public final class DoorLeapPolicyTest {
    private static void check(boolean value){if(!value)throw new AssertionError("Door opener leap guard failed");}
    public static void run() {
        check("Teammate".equals(DoorLeapPolicy.opener("[MVP+] Teammate opened a WITHER door!")));
        check("Teammate".equals(DoorLeapPolicy.opener("§aTeammate opened a WITHER door!")));
        check(DoorLeapPolicy.opener("Party > Teammate opened a WITHER door!")==null);
        check(DoorLeapPolicy.opener("Teammate opened a chest!")==null);
        check(DoorLeapPolicy.eligible("Me","Mate",false,1000,true,true,false,false));
        check(!DoorLeapPolicy.eligible("Me","Me",false,1000,true,true,false,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",true,1000,true,true,false,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",false,120001,true,true,false,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",false,1000,false,true,false,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",false,1000,true,false,false,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",false,1000,true,true,true,false));
        check(!DoorLeapPolicy.eligible("Me","Mate",false,1000,true,true,false,true));
        check(!DoorLeapPolicy.confirmed(false,true,true));
        check(!DoorLeapPolicy.confirmed(true,false,false));
        check(DoorLeapPolicy.confirmed(true,true,false));
        check(DoorLeapPolicy.confirmed(true,false,true));
        System.out.println("Door opener Infinileap: 16 parser, target, concurrency and confirmation checks passed");
    }
}
