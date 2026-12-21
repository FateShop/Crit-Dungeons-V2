package com.github.noamm9.untitled.dev;

public final class M3TrialPolicy {
    public static boolean qualifies(long campStartMs,boolean watcherClear,boolean failed) {
        return campStartMs>=0&&campStartMs<45000&&watcherClear&&!failed;
    }
}
