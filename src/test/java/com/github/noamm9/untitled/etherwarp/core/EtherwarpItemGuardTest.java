package com.github.noamm9.untitled.etherwarp.core;

public final class EtherwarpItemGuardTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        var before=new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","item-a",61);
        var refreshed=new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","item-a",61);
        check(EtherwarpItemGuard.rejection(2,2,before,refreshed)==null,"Replaced stack object with unchanged stable identity must remain usable");
        check(EtherwarpItemGuard.rejection(2,3,before,refreshed)!=null,"Real hotbar switch must still stop");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","item-b",61))!=null,"Different item UUID in the same slot must stop");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:iron_sword","ASPECT_OF_THE_VOID","item-a",61))!=null,"Changed base item must stop");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","HYPERION","item-a",61))!=null,"Wither Blade cannot replace the Etherwarp weapon");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","item-a",57))!=null,"Changed tuning/range must stop");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","item-a",Double.NaN))!=null,"Invalid range must stop");
        check(EtherwarpItemGuard.rejection(2,2,before,null)!=null,"Missing Etherwarp capability must stop");
        check(EtherwarpItemGuard.rejection(2,2,before,new EtherwarpItemGuard.Identity("minecraft:diamond_shovel","ASPECT_OF_THE_VOID","",61))!=null,"Losing a known identity must stop");
        var conduit=new EtherwarpItemGuard.Identity("minecraft:player_head","ETHERWARP_CONDUIT","",57);
        check(EtherwarpItemGuard.rejection(1,1,conduit,conduit)==null,"UUID-less items retain base-ID/capability checks");
        System.out.println("Etherwarp stable item guard: "+checks+" checks passed.");
    }
}
