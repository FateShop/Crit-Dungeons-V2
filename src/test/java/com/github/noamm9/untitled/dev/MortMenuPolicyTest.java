package com.github.noamm9.untitled.dev;

public final class MortMenuPolicyTest {
    private static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
    public static void run() {
        check(MortMenuPolicy.master("Catacombs","§cMaster Mode"),"Select actual Master Mode entry");
        check(!MortMenuPolicy.master("Bank","Master Mode"),"Do not click unrelated menus");
        check(!MortMenuPolicy.master("Catacombs","Master Mode Floor III"),"A floor head is not the mode switch");
        check(MortMenuPolicy.floorThree("Master Mode Catacombs","The Catacombs - Floor III"),"Recognize Roman floor III");
        check(MortMenuPolicy.floorThree("Master Mode","Floor 3"),"Recognize numeric floor 3");
        check(MortMenuPolicy.floorThree("Catacombs Gate","MM The Catacombs - Floor III"),"Recognize the actual server menu without a changed title");
        check(!MortMenuPolicy.floorThree("Catacombs","Floor III"),"Never queue normal F3");
        check(!MortMenuPolicy.floorThree("Master Mode","Floor II"),"Never choose M2");
        check(!MortMenuPolicy.floorThree("Master Mode","Floor IIII"),"Require exact Roman number boundary");
        check(MortMenuPolicy.confirm("Confirm Dungeon","§aConfirm"),"Confirm the dungeon entry");
        check(!MortMenuPolicy.confirm("Auction House","Confirm"),"An unrelated confirm action must be rejected");
        check(!MortMenuPolicy.confirm("Confirm Dungeon","Cancel"),"Never click Cancel as Confirm");
        check(MortMenuPolicy.confirm("Undersized party!","Undersized party!",java.util.List.of("Your party: Solo","Click to play anyway!")),"Accept the observed solo-entry confirmation");
        check(!MortMenuPolicy.confirm("Undersized party!","Find a Party",java.util.List.of("Your party: Solo","Click to play anyway!")),"Do not use Party Finder as solo confirmation");
        check(!MortMenuPolicy.confirm("Undersized party!","Undersized party!",java.util.List.of("You need more players")),"A size requirement without a solo-entry affordance must not be clicked");
        check(MortNpcBodyPolicy.score(2,0,0)==0,"Live Mort body at the same coordinates as his hologram must resolve");
        check(MortNpcBodyPolicy.score(2,0,-2.2)==0,"Also support an elevated hologram");
        check(!Double.isFinite(MortNpcBodyPolicy.score(4,0,-2.2)),"A real player under the label must never be selected as Mort");
        check(!Double.isFinite(MortNpcBodyPolicy.score(2,1,0)),"Do not interact with a neighboring NPC");
        check(!Double.isFinite(MortNpcBodyPolicy.score(2,0,3)),"Do not associate a different vertical entity");
        System.out.println("Mort M3: 20 mode, floor, solo confirmation and live hologram/NPC identity checks passed.");
    }
}
