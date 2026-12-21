package com.github.noamm9.untitled.mastermode;

public final class BossCountdownTest {
    private static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    public static void run() {
        var now = new java.util.concurrent.atomic.AtomicLong();
        var timer = new BossCountdown("[BOSS] The Professor: Oh? You found my Guardians' one weakness?", now::get);
        String message = "  \u00a7c[BOSS] The Professor: Oh? You found my Guardians\u2019 one weakness?  ";
        check(!timer.chat(false, message, 114));
        check(!timer.chat(true, "Player: " + message, 114));
        check(timer.chat(true, message, 114));
        now.set(5650); check(!timer.tick());
        check(timer.remaining() == 1);
        now.set(5700); check(timer.tick());
        check(!timer.chat(true, message, 114));
        now.set(7800); check(!timer.tick());
        check(timer.remaining() == null);
        timer.reset(); check(timer.chat(true, message, 114));
        timer.reset(); check(timer.remaining() == null); check(!timer.tick());
        now.set(0);
        var livid = new BossCountdown("[BOSS] Livid: This Orb you see, is Thorn, or what is left of him.", now::get);
        check(!livid.chat(true, "[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.", 260));
        check(livid.chat(true, "[BOSS] Livid: This Orb you see, is Thorn, or what is left of him.", 260));
        now.set(12999); check(livid.remaining() == 1); check(!livid.tick());
        now.set(13000); check(livid.tick()); check(!livid.tick());
        timer.reset(); now.set(0); check(timer.chat(true, message, 106));
        now.set(5300); check(timer.tick());
        System.out.println("Boss countdown: trigger normalization, floor gate, exact tick prompt, duplicate prevention and resets passed.");
    }
}
