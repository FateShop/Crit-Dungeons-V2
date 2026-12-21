package com.github.noamm9.untitled.autoclear;

import java.util.*;
import static com.github.noamm9.untitled.autoclear.DungeonBloodFrontier.*;

public final class DungeonBloodFrontierTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        check(BloodRushRetryPolicy.delay(1)==1000,"First interruption waits before reconciliation");
        check(BloodRushRetryPolicy.rootReason("Could not start room clear: Blood Rush recovering: Could not start room clear: Blood Rush recovering: Died during health recovery").equals("Died during health recovery"),"Retry reasons must preserve the root failure instead of nesting on every retry");
        check(BloodRushRetryPolicy.delay(2)==2000&&BloodRushRetryPolicy.delay(3)==4000,"Repeated failures back off without packet bursts");
        check(BloodRushRetryPolicy.delay(1000)==5000&&BloodRushRetryPolicy.delay(Integer.MAX_VALUE)==5000,"Retry count never ends the run or overflows backoff");
        check(!KeyPickupRecovery.mayReposition(3000,1999,1),"Key movement waits two seconds after the confirmed landing");
        check(KeyPickupRecovery.mayReposition(3000,2000,1),"A distinct bounded pickup retry is allowed after settlement");
        check(!KeyPickupRecovery.mayReposition(10000,5000,3),"No fourth pickup repositioning in the same sweep");
        var entrance=new Door("entrance","E","A",false);
        var lock=new Door("lock","A","B",true);
        var first=next("E",List.of(entrance,lock),Set.of(),Set.of("E"),Set.of());
        check(first!=null&&first.door().equals("entrance")&&first.nextRoom().equals("A"),"Start toward nearby key-door room without a known Blood room");
        check(next("A",List.of(entrance,lock),Set.of("entrance"),Set.of("E","A"),Set.of()).door().equals("lock"),"Next room must use its local Wither door");
        var unknown=new Door("unknown","A",null,true);
        var frontier=next("A",List.of(unknown),Set.of(),Set.of("A"),Set.of());
        check(frontier!=null&&frontier.nextRoom()==null,"Mapped lock with unknown far room must remain actionable");
        check(next("A",List.of(new Door("normal-frontier","A",null,false)),Set.of(),Set.of("A"),Set.of())!=null,"Unloaded open entrance must allow approaching for discovery");
        var fairyIn=new Door("fairy-in","B","F",false);var fairyOut=new Door("fairy-out","F","C",true);
        check(next("B",List.of(lock,fairyIn,fairyOut),Set.of("lock"),Set.of("A","B"),Set.of()).door().equals("fairy-in"),"Fairy entrance can be open normal passage");
        check(next("F",List.of(lock,fairyIn,fairyOut),Set.of("lock","fairy-in"),Set.of("A","B","F"),Set.of()).door().equals("fairy-out"),"Fairy exit remains the next key door");
        check(next("B",List.of(lock),Set.of("lock"),Set.of("A","B"),Set.of())==null,"Do not ping-pong through a crossed Wither door");
        var shortcut=new Door("nearest","E","C",true);
        check(next("E",List.of(entrance,lock,shortcut),Set.of(),Set.of("E"),Set.of()).door().equals("nearest"),"Choose nearest reachable key frontier, not the first distant lock in scanner order");
        check(next("E",List.of(shortcut),Set.of(),Set.of("E"),Set.of("C"))==null,"Puzzle/trap destinations remain excluded");
        check(next("E",List.of(),Set.of(),Set.of("E"),Set.of())==null,"No fabricated route without discovered doors");
        check(next("A",List.of(lock),Set.of(),Set.of("A"),Set.of()).door().equals("lock"),"Teammate-opened metadata still follows the unvisited frontier; collision decides whether to click");
        var blood=new Door("blood","C","Blood",true);
        check(next("C",List.of(blood),Set.of(),Set.of("C"),Set.of()).nextRoom().equals("Blood"),"Adjacent Blood door uses the same incremental selection");
        System.out.println("Incremental Blood doorway selection: "+checks+" checks passed.");
    }
}
