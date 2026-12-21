package com.github.noamm9.untitled.autoclear;

import com.github.noamm9.untitled.etherwarp.core.Geometry.Rotation;

public final class BeamAimLeaseTest {
    private static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void run() {
        var lease=new BeamAimLease();var camera=new Rotation(0,0);var target=new Rotation(90,20);
        check(lease.cost(target,camera,1,0)==2,"Initial changed aim needs one look and one swing");
        lease.hold(target,1,0);
        check(lease.cost(target,camera,1,250)==1,"Stationary target needs only a swing on subsequent shots");
        check(lease.cost(new Rotation(91,20),camera,1,250)==2,"Moving target needs an updated look, never a stale aim");
        check(lease.get(2,250)==null,"A weapon switch cannot inherit the beam aim");
        check(lease.get(1,750)==null,"Idle aim must expire");
        check(BeamAimLease.same(new Rotation(-180,0),new Rotation(180,0)),"Equivalent wrapped yaw must not send an extra look");
        check(!lease.redundantLook(false,true,false),"No look may be suppressed before a server aim is sent");
        lease.sentLook(true,false);
        for(int tick=0;tick<20;tick++)check(lease.redundantLook(false,true,false),"Twenty repeated camera-only updates add no server aim information");
        check(!lease.redundantLook(true,true,false),"Movement positions must always be preserved");
        check(!lease.redundantLook(false,false,false),"Airborne transition must always be preserved");
        check(!lease.redundantLook(false,true,true),"Horizontal collision changes must always be preserved");
        lease.sentLook(false,true);
        check(lease.redundantLook(false,false,true),"Only the already-sent flag combination can be suppressed");
        check(lease.clear()&&!lease.held(),"World/teleport cancellation clears the lease");
        check(!lease.redundantLook(false,false,true),"Teleport/world/weapon cleanup cannot suppress the next controller's look");
        check(!lease.clear(),"Cleanup is idempotent");
        System.out.println("Mage beam aim lease: 34 cost, tracking, timeout, movement preservation and redundant look checks passed.");
    }
}
