package com.github.noamm9.untitled.autoclear;

public final class MinibossIceControllerTest {
    private static void check(boolean value){if(!value)throw new AssertionError("Miniboss spray scheduling failed");}
    public static void run() {
        var c=new MinibossIceController();
        check(MinibossIceController.keepRecent(750,0,true,true,true));
        check(!MinibossIceController.keepRecent(751,0,true,true,true));
        check(!MinibossIceController.keepRecent(500,0,false,true,true));
        check(!MinibossIceController.keepRecent(500,0,true,false,true));
        check(!MinibossIceController.keepRecent(500,0,true,true,false));
        check(MinibossIceController.wand("ICE_SPRAY_WAND"));check(MinibossIceController.wand("STARRED_ICE_SPRAY_WAND"));check(!MinibossIceController.wand("HYPERION"));
        check(c.ready(100,false,true,true,true,false));
        check(!c.ready(100,true,true,true,true,false));check(!c.ready(100,false,false,true,true,false));
        check(!c.ready(100,false,true,false,true,false));check(!c.ready(100,false,true,true,false,false));check(!c.ready(100,false,true,true,true,true));
        c.sent(100,5000,42);check(!c.ready(5099,false,true,true,true,false));
        check(c.acknowledge(300)==42);check(c.acknowledge(301)==-1);
        check(c.followup(300)==42);c.finishFollowup();check(c.followup(301)==-1);
        c.sent(1000,5000,44);check(c.followup(2200)==44);check(c.followup(2201)==-1);
        c.sent(100,5000,42);
        c.clearPending();check(!c.ready(5099,false,true,true,true,false));
        check(c.ready(5100,false,true,true,true,false));
        c.sent(5100,3000,43);check(c.acknowledge(7000)==-1);
        check(!c.ready(8099,false,true,true,true,false));check(c.ready(8100,false,true,true,true,false));
        c.reset();check(c.ready(0,false,true,true,true,false));
        System.out.println("Miniboss Ice Spray: wand IDs, shared cooldown, no teleport overlap and acknowledgement scheduling checks passed");
    }
}
