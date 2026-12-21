package com.github.noamm9.untitled.dungeonmap;

/** Arrival is a confirmed navigation outcome, never a predicted camera position or an intermediate room crossing. */
public final class DungeonRoomTravelPolicy {
    public enum Outcome { WAIT, FAIL, FINISH, START_CLEAR }
    public static Outcome arrival(boolean running,boolean allHopsConfirmed,boolean insideSelectedRoom,boolean clearRequested) {
        if(running)return Outcome.WAIT;
        if(!allHopsConfirmed||!insideSelectedRoom)return Outcome.FAIL;
        return clearRequested?Outcome.START_CLEAR:Outcome.FINISH;
    }
}
