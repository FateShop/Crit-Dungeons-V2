package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;
import static com.github.noamm9.untitled.autoclear.DungeonRoomSearchPolicy.*;

public final class DungeonRoomSearchPolicyTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        check(confirmed(true,List.of("CLEARED")),"White check must confirm kill clear without waiting for all secrets");
        check(confirmed(true,List.of("GREEN")),"Green check is also complete");
        check(!confirmed(false,List.of("CLEARED")),"Uncalibrated or stale map cannot certify a room");
        check(!confirmed(true,List.of("DISCOVERED","UNDISCOVERED","UNOPENED","FAILED")),"Visited or failed room is not cleared");
        check(confirmed(true,List.of("DISCOVERED","CLEARED","DISCOVERED")),"Multi-section room check mark can appear on any connected section");
        check(decide(false,0,249,0,90000)==Action.WAIT,"Allow a short grace for entity/map updates after a kill");
        check(decide(false,0,250,0,90000)==Action.SEARCH,"Begin exploration at the new grace boundary without declaring victory");
        check(decide(false,0,30000,30000,90000)==Action.SEARCH,"Even a long empty scan must not certify a clear");
        check(decide(false,0,90000,90000,90000)==Action.TIMEOUT,"Search must be bounded and report unconfirmed timeout");
        check(decide(true,0,0,0,90000)==Action.COMPLETE,"Only official map evidence finishes the room");
        check(decide(true,2,0,0,90000)==Action.COMPLETE,"Official clear overrides lingering client name tags");
        check(decide(false,1,10000,10000,90000)==Action.COMBAT,"A newly revealed mob interrupts idle exploration");
        check(decide(false,1,0,0,90000)==Action.COMBAT,"A detected mob bypasses the empty-room grace immediately");
        var source=new Vec(0,69,0);var nearby=new Vec(3,69,0);var next=new Vec(10,69,0);var far=new Vec(22,69,0);var upstairs=new Vec(0,75,0);
        check(choose(List.of(nearby,next,far),List.of(source),source).equals(next),"Choose nearest uncovered loaded vantage");
        check(choose(List.of(nearby),List.of(source),source)==null,"Avoid shuffling around already covered cells");
        check(choose(List.of(upstairs),List.of(source),source).equals(upstairs),"Search must cover other floors in Layers-style rooms");
        check(choose(List.of(next,far),List.of(source,next),source).equals(far),"Visited vantages must not be chosen repeatedly");
        check(choose(List.of(next),List.of(source,next),source)==null,"Exhausting loaded viewpoints is not a completion signal");
        for(long idle:new long[]{1500,5000,10000,30000,89999})
            check(decide(false,0,idle,idle,90000)!=Action.COMPLETE,"No empty duration may create a false room-clear event");
        System.out.println("Dungeon room completion/search: "+checks+" checks passed.");
    }
}
