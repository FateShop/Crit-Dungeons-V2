package com.github.noamm9.untitled.autoclear;

/** Menu/packet admission and an actual equip acknowledgement have separate clocks. */
public final class LoadoutTransactionTiming {
    public static boolean expired(long now,long began,long selectedAt) {
        return now-began>=15000 || (selectedAt==Long.MIN_VALUE ? now-began>=10000 : now-selectedAt>=4000);
    }
}
