package com.github.noamm9.untitled.mastermode;

public final class TerracottaWavesTest {
    private static void expect(int expected, TerracottaWaves waves) {
        if (waves.phase() != expected) throw new AssertionError("Expected " + expected + ", got " + waves.phase());
    }
    public static void main(String[] args) {
        BossCountdownTest.run();
        var waves = new TerracottaWaves();
        waves.block(1, false, true); waves.block(1, true, false); expect(0, waves);
        waves.start(); expect(1, waves);
        for (int i = 0; i < 20; i++) waves.block(i, false, true);
        expect(1, waves);
        waves.block(0, true, false); expect(2, waves);
        waves.block(0, true, false); expect(2, waves);
        for (int i = 1; i < 20; i++) waves.block(i, true, false);
        expect(2, waves);
        waves.start(); expect(2, waves); // Duplicate dialogue must not reset progress.
        for (int phase = 3; phase <= 7; phase++) {
            waves.block(0, false, true); waves.block(0, false, true);
            waves.block(0, true, false); expect(Math.min(5, phase), waves);
        }
        waves.finish(); waves.block(0, false, true); waves.block(0, true, false); expect(0, waves);
        waves.start(); expect(1, waves); waves.reset(); expect(0, waves);
        System.out.println("Terracotta waves: inactive, per-pedestal generations, duplicate updates, cap and cleanup passed.");
    }
}
