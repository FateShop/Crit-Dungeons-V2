package com.github.noamm9.untitled.autoclear;

/** Ordered gates shared by the Blood-run controller: clear proof, route, door proof, then travel. */
public final class DungeonBloodPolicy {
    public enum Action { ARRIVED, CLEAR, WAIT_MAP, TRAVEL, WAIT_KEY, CLICK }
    public static Action next(boolean blood,boolean combatRoom,boolean clearConfirmed,boolean nextKnown,boolean open,int keys) {
        if(blood)return Action.ARRIVED;
        if(combatRoom&&!clearConfirmed)return Action.CLEAR;
        if(!nextKnown)return Action.WAIT_MAP;
        if(open)return Action.TRAVEL;
        return keys>0?Action.CLICK:Action.WAIT_KEY;
    }
}
