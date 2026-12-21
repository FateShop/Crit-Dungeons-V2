package com.github.noamm9.untitled.autoclear;
import java.util.concurrent.atomic.AtomicLong;
public final class BloodRushTimingsTest {
    private static void check(boolean b){if(!b)throw new AssertionError("Blood Rush split accounting");}
    public static void run(){
        AtomicLong clock=new AtomicLong(100);
        BloodRushTimings t=new BloodRushTimings(clock::get);
        t.start();t.beginRoute();t.state("Calculating");clock.addAndGet(17);
        t.state("Waiting for landing");clock.addAndGet(31);t.routeFailed("timeout");
        check(t.snapshot().get("Failed Route")==48);check(t.snapshot().get("Calculating")==0);
        check(t.failures()==1&&t.recalculating());t.routeFailed("duplicate");check(t.failures()==1);
        t.beginRoute();t.state("Recalculating");clock.addAndGet(13);t.routeSucceeded();
        t.state("HyperionSpam");clock.addAndGet(42);
        check(t.snapshot().values().stream().mapToLong(Long::longValue).sum()==103);
        check(t.snapshot().get("Recalculating")==13&&!t.recalculating());
        t.stop();clock.addAndGet(1000);check(t.snapshot().values().stream().mapToLong(Long::longValue).sum()==103);
        t.start();check(t.snapshot().values().stream().mapToLong(Long::longValue).sum()==0&&t.failures()==0);
        System.out.println("Blood Rush timing conservation / failed route / freeze / reset checks passed");
    }
}
