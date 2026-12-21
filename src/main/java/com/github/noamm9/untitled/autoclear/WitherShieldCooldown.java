package com.github.noamm9.untitled.autoclear;

/** Conservative five-second local shield model. A sent cast is not server acceptance evidence. */
public final class WitherShieldCooldown {
    private long readyAt=Long.MIN_VALUE;
    public synchronized void castAttempt(long now) { if(ready(now))readyAt=now+5000; }
    public synchronized boolean ready(long now) { return readyAt==Long.MIN_VALUE||now>=readyAt; }
    public synchronized long remaining(long now) {return ready(now)?0:readyAt-now;}
    public synchronized void reset() {readyAt=Long.MIN_VALUE;}
}
