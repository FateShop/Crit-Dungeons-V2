package com.github.noamm9.untitled.autoclear;

import com.github.noamm9.untitled.etherwarp.core.Geometry.Rotation;

/** Keep one server-side aim across a beam burst; camera state is never mutated. */
public final class BeamAimLease {
    private Rotation aim;private int slot;private long until;
    private boolean sentFlags,onGround,horizontalCollision;
    public static boolean same(Rotation a,Rotation b) {
        double yaw=((a.yaw()-b.yaw()+540)%360+360)%360-180;
        return Math.abs(yaw)<.001&&Math.abs(a.pitch()-b.pitch())<.001;
    }
    public synchronized Rotation get(int currentSlot,long now){return aim!=null&&slot==currentSlot&&now<until?aim:null;}
    public synchronized boolean held(){return aim!=null;}
    public synchronized int cost(Rotation next,Rotation camera,int currentSlot,long now) {
        Rotation current=get(currentSlot,now);
        return same(next,current==null?camera:current)?1:2;
    }
    public synchronized void hold(Rotation next,int currentSlot,long now){aim=next;slot=currentSlot;until=now+750;}
    /** A repeated camera look does not change the held server aim. Preserve position and flag changes. */
    public synchronized boolean redundantLook(boolean hasPosition,boolean ground,boolean collision) {
        return !hasPosition&&sentFlags&&onGround==ground&&horizontalCollision==collision;
    }
    public synchronized void sentLook(boolean ground,boolean collision) {
        sentFlags=true;onGround=ground;horizontalCollision=collision;
    }
    public synchronized boolean clear(){boolean had=aim!=null;aim=null;sentFlags=false;return had;}
}
