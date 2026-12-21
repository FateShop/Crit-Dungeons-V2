package com.github.noamm9.untitled.autoclear;

import java.util.*;
import static com.github.noamm9.untitled.autoclear.ClearAllFrontier.*;

public final class ClearAllFrontierTest {
    private static int checks;
    private static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    private static Room room(String id,boolean cleared){return new Room(id,true,true,cleared);}
    public static void run() {
        for(String type:List.of("NORMAL","RARE","CHAMPION"))check(combatType(type),"Eligible combat type "+type);
        for(String type:List.of("PUZZLE","TRAP","FAIRY","ENTRANCE","BLOOD"))check(!combatType(type),"Noncombat/unsupported room is not a clear target: "+type);
        var rooms=List.of(room("A",true),room("B",false),room("C",false),room("D",true));
        var doors=List.of(new Door("ab","A","B"),new Door("ac","A","C"),new Door("ad","A","D"));
        var first=next("A",rooms,doors,Set.of(),Set.of());
        check(first.action()==Action.STEP&&first.door().equals("ab")&&first.remaining()==2&&first.total()==4,"Choose a deterministic nearest uncleared branch");
        var afterB=List.of(room("A",true),room("B",true),room("C",false),room("D",true));
        check(next("B",afterB,doors,Set.of(),Set.of("ab")).next().equals("A"),"Backtrack through an already-cleared room to the remaining branch");
        check(next("A",afterB,doors,Set.of(),Set.of("ab")).next().equals("C"),"A visited room is not mistaken for a cleared room");
        var fairy=List.of(room("A",true),new Room("F",false,true,false),room("C",false));
        check(next("A",fairy,List.of(new Door("af","A","F"),new Door("fc","F","C")),Set.of(),Set.of()).next().equals("F"),"Fairy is allowed as transit to a combat room");
        var unknown=List.of(room("A",true),new Room("U",true,false,false));
        check(next("A",unknown,List.of(new Door("au","A","U")),Set.of(),Set.of()).action()==Action.STEP,"Explore an unidentified connected room after known goals");
        check(next("A",List.of(room("A",true)),List.of(new Door("au","A",null)),Set.of(),Set.of()).action()==Action.STEP,"An unresolved discovered doorway prevents premature completion");
        check(next("A",List.of(room("A",true)),List.of(new Door("ablood","A",null)),Set.of(),Set.of("ablood")).action()==Action.COMPLETE,"Already-crossed unresolved edges are not explored forever");
        check(next("A",rooms,List.of(new Door("ab","A","B")),Set.of("B"),Set.of()).action()==Action.WAIT,"Blocked or disconnected uncleared rooms cannot be reported complete");
        check(next("A",unknown,List.of(),Set.of(),Set.of()).action()==Action.WAIT,"An unidentified disconnected room prevents completion");
        check(next("A",List.of(room("A",true)),List.of(),Set.of(),Set.of()).action()==Action.COMPLETE,"Server-cleared identified combat set can complete");
        check(next("entrance",List.of(new Room("entrance",false,true,false)),List.of(),Set.of(),Set.of()).action()==Action.WAIT,"Empty startup map cannot claim success");
        var locked=List.of(new Door("ab","A","B",true),new Door("ad","A","D"),new Door("dc","D","C"));
        check(next("A",rooms,locked,Set.of(),Set.of()).next().equals("D"),"Prefer reachable open branches before a keyless Wither door");
        check(next("A",List.of(room("A",true),room("B",false)),List.of(new Door("ab","A","B",true)),Set.of(),Set.of()).next().equals("B"),"Key-door frontier remains available when no free branch remains");
        var cycle=List.of(new Door("ab","A","B"),new Door("ba","B","A"),new Door("bc","B","C"),new Door("ca","C","A"));
        check(next("A",afterB,cycle,Set.of(),Set.of()).next().equals("C"),"Graph cycles terminate without losing uncleared targets");
        System.out.println("Clear All topology: "+checks+" eligibility, branching, exploration, key-door and completion checks passed.");
    }
}
