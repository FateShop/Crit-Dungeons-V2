package com.github.noamm9.untitled.autoclear;

/** A few distinct confirmed repositionings, not a repeated item-use burst. */
public final class KeyPickupRecovery {
    public static boolean mayReposition(long waiting,long sinceMove,int moves) {
        return waiting>=2000&&sinceMove>=2000&&moves<3;
    }
}
