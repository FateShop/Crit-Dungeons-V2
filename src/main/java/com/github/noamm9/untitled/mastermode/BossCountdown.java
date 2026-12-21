package com.github.noamm9.untitled.mastermode;

/** A boss dialogue is sufficient to arm; packet-derived boss coordinates are not a prerequisite. */
public final class BossCountdown {
    private final String trigger;
    private final java.util.function.LongSupplier clock;
    private Long deadline;
    private boolean announced;
    private boolean seen;
    public BossCountdown(String trigger) { this(trigger, () -> System.nanoTime() / 1_000_000L); }
    public BossCountdown(String trigger, java.util.function.LongSupplier clock) {
        this.trigger = normalize(trigger); this.clock = clock;
    }
    private static String normalize(String text) {
        return text.replaceAll("\u00a7[0-9A-FK-ORa-fk-or]", "")
            .replace('\u2019', '\'').replace('\u00a0', ' ').strip();
    }
    public boolean chat(boolean matchingFloor, String text, int ticks) {
        if (!matchingFloor || seen || !normalize(text).equals(trigger)) return false;
        seen = true;
        deadline = clock.getAsLong() + ticks * 50L;
        return true;
    }
    public Integer remaining() {
        if (deadline == null) return null;
        long ms = deadline - clock.getAsLong();
        if (ms < -2000) return null;
        return (int) Math.ceil(ms / 50.0);
    }
    public boolean tick() {
        Integer left = remaining();
        if (left == null || left > 0 || announced) return false;
        announced = true;
        return true;
    }
    public void reset() { deadline = null; seen = false; announced = false; }
}
