package com.github.noamm9.untitled.autoclear;

import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;

/** One outstanding Wither Impact movement cast, confirmed by a received server teleport. */
public final class DungeonImpactController {
    public enum State { IDLE, WAITING, CONFIRMED, DIVERGED, TIMED_OUT }
    private State state=State.IDLE;
    private Vec expected;
    private long sentAt;
    private int lastId=Integer.MIN_VALUE;
    public State state(){return state;}
    public Vec destination(){return expected;}
    public void begin(Vec destination,long now) {
        if(state==State.WAITING)throw new IllegalStateException("Wither Impact already pending");
        expected=destination;sentAt=now;state=State.WAITING;
    }
    public boolean confirm(int id,Vec position) {
        if(state!=State.WAITING||id==lastId)return false;
        lastId=id;state=position.distance(expected)<=1.5?State.CONFIRMED:State.DIVERGED;return true;
    }
    public State poll(long now) {
        if(state==State.WAITING&&now-sentAt>=1500)state=State.TIMED_OUT;
        return state;
    }
    public void clear(){state=State.IDLE;expected=null;}
    public void reset(){clear();lastId=Integer.MIN_VALUE;}
    /** Full-distance casts may approach from outside the blast radius, or orbit inside it. */
    public static boolean clearingMoveUseful(double before,double after,double moved,double range) {
        if(!Double.isFinite(before)||!Double.isFinite(after)||!Double.isFinite(moved)||
           !Double.isFinite(range)||range<=0||before<0||after<.75||moved<1||moved>11)return false;
        double radius=Math.min(4,range);
        return after<=radius || (before>radius && after<=before-1);
    }
    /** Air endpoints require a verified, unobstructed short drop, never an assumed future cast. */
    public static boolean safeDrop(double drop) {
        return Double.isFinite(drop)&&drop>=0&&drop<=3;
    }
    public static boolean useful(double before,double after,boolean mini,double desired,double band) {
        if(!Double.isFinite(before)||!Double.isFinite(after)||after<.75)return false;
        if(!mini)return after<=before-1;
        // A retreat must create an attack window, not merely step back just across the inner boundary.
        if(before<desired-band)return DungeonClearPolicy.retreatLandingUseful(before,after,desired);
        return after>=desired-band && Math.abs(after-desired)<=Math.abs(before-desired)-1;
    }
}
