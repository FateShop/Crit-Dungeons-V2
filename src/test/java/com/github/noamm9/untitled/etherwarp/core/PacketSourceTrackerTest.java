package com.github.noamm9.untitled.etherwarp.core;

public final class PacketSourceTrackerTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private static StackTraceElement frame(String c,String m){return new StackTraceElement(c,m,"fixture",1);}
    public static void run() throws Exception {
        check(PacketSourceTracker.addon("auto-clear/beam")&&PacketSourceTracker.addon("etherwarp/use")&&PacketSourceTracker.addon("blood-run/clickDoor")&&PacketSourceTracker.addon("addon/DeveloperControl.send"),"All addon action owners count toward the second");
        check(!PacketSourceTracker.addon("protocol")&&!PacketSourceTracker.addon("client-other/LocalPlayer.sendPosition")&&!PacketSourceTracker.addon("upstream/Other.send"),"Protocol, vanilla and unrelated upstream traffic are not addon actions");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.utils.GuiUtils","clickSlot"),frame("com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts","click")}).equals("addon/DungeonRoomLoadouts.click"),"Addon menu actions must retain attribution through upstream helpers");
        var tracker=new PacketSourceTracker();
        Object packet=new String("equal"),other=new String("equal");
        tracker.tag(packet,"auto-clear/beam",10);
        check(tracker.source(other,10).equals("unattributed-write"),"Equal packets must not share identity tags");
        var result=new java.util.concurrent.FutureTask<>(()->tracker.source(packet,20));
        var thread=new Thread(result);thread.start();
        check(result.get().equals("auto-clear/beam"),"Network write lost client attribution");
        tracker.tag(packet,"wrong-replacement",30);
        check(tracker.source(packet,30).equals("auto-clear/beam"),"Repeat observation overwrote original send source");
        check(tracker.source(packet,30011).equals("unattributed-write"),"Expired packet retained");
        for(int i=0;i<5000;i++)tracker.tag(new Object(),"source",30012);
        check(tracker.size()==4096,"Identity storage must remain bounded");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.untitled.autoclear.DungeonClearCombat","beam")}).equals("auto-clear/beam"),"Beam classification");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.untitled.etherwarp.EtherwarpPacketSender","enforce")}).equals("etherwarp/enforce"),"Replacement classification");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear","clickDoor")}).equals("blood-run/clickDoor"),"Door classification");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics","record"),frame("net.minecraft.client.player.LocalPlayer","sendPosition")}).equals("client-other/LocalPlayer.sendPosition"),"Observer must not label itself as sender");
        check(PacketSourceTracker.classify(new StackTraceElement[]{frame("com.github.noamm9.utils.SomeHelper","send")}).equals("upstream/SomeHelper.send"),"Upstream classification");
        check(PacketSourceTracker.classify(new StackTraceElement[0]).equals("client-other/unknown"),"Missing source must remain unknown");
        var meter=new PacketTrafficMeter();meter.begin("auto-clear",100);meter.record("beam",120);meter.end(200);meter.record("manual",250);meter.resume();meter.record("etherwarp",300);
        check(meter.run().get("beam")==1&&meter.run().get("manual")==1&&meter.run().get("etherwarp")==1,"Nested route erased incident history");
        check(meter.after().isEmpty()&&!meter.complete(20000),"Resumed active controller must not expire at old stop time");
        meter.end(20000);check(!meter.complete(30000)&&meter.complete(30001),"Post-run capture must follow the final controller stop");
        var nativePacket=new Object();tracker.tag(nativePacket,"client-other/Minecraft.startAttack",40000);
        check(tracker.claimNative(nativePacket,"addon/DungeonBloodCamp.nativeBeamClick",40001),"Pending native input can claim its actual queued packet");
        check(PacketSourceTracker.addon(tracker.source(nativePacket,40002)),"Actual native click must charge addon admission, not leave a phantom reservation");
        check(!tracker.claimNative(nativePacket,"addon/other",40003),"Another controller cannot steal established packet ownership");
        var protocol=new Object();tracker.tag(protocol,"protocol",40000);
        check(!tracker.claimNative(protocol,"addon/camp",40001),"Mandatory protocol packets can never be claimed as beam actions");
        check(tracker.source(nativePacket,70001).equals("unattributed-write"),"Native ownership preserves the bounded original packet lifetime");
        System.out.println("Packet source tracking: "+checks+" checks passed.");
    }
}
