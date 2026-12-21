package com.github.noamm9.untitled.etherwarp.core;
import com.github.noamm9.untitled.autoclear.AutomationWarningLatch;
public final class AutomationSafetyTest {
 private static int checks;
 private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Automation safety check "+checks);}
 public static void run(){
  var p=new EtherwarpSendPacer();check(p.ready(0,0));check(p.commit(0));
  check(!p.commit(0));check(p.waitMillis(299)==1);check(p.commit(300));
  // Starting another route uses the same pacer and cannot clear prior sends.
  check(!p.ready(300,0));check(!p.ready(600,1));check(p.ready(600,0));
  for(int i=2;i<8;i++)check(p.commit(i*300L));
  check(p.waitMillis(2400)==2600);check(!p.commit(4999));check(p.commit(5000));
  check(!p.commit(5000));check(p.commit(5300));
  p.reset();check(p.commit(5300));check(!p.commit(5301));
  var latch=new AutomationWarningLatch();check(!latch.blocked());
  check(!latch.trip("Party > User: Sending packets too fast"));
  check(latch.trip("\u00a7cWe have detected badly behaving modifications being used on your account."));
  String reason=latch.reason();check(latch.blocked());check(!latch.trip("Sending packets too fast!"));
  check(latch.reason().equals(reason));check(latch.blocked()); // World changes have no reset path.
  latch.reset();check(!latch.blocked());check(latch.trip("Sending packets too fast!"));
  latch.reset();check(latch.trip("A kick occurred in your connection, so you were put in the SkyBlock lobby!"));
  check(AutomationWarningLatch.warning("Your ability is on cooldown")==null);
  System.out.println("Automation safety: "+checks+" checks passed.");
 }
}
