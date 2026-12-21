package com.github.noamm9.untitled.bloodcamp;

import static com.github.noamm9.untitled.bloodcamp.BloodCampController.*;

public final class BloodCampControllerTest {
    private static int checks;
    private static void check(boolean b,String message) { checks++;if(!b)throw new AssertionError(message); }

    private static void checkInitialGroupPolicy() {
        check(!BloodCampController.initialCleared(false,0,0,1000),"An unobserved group is not confirmed dead");
        check(!BloodCampController.initialCleared(true,1,0,1000),"Unloading an initial mob must not count as killing it");
        check(!BloodCampController.initialCleared(true,0,1,1000),"A newly loaded living mob prevents departure");
        check(!BloodCampController.initialCleared(true,0,0,499),"A quiet observation interval precedes portal-wait travel");
        check(BloodCampController.initialCleared(true,0,0,500),"Confirmed initial kills permit portal-wait travel");
    }

    private static void checkBloodMobTargets() {
        check(BloodMobPolicy.target(true,false,false,false,false,true,true,false,false),"Named player-model Watcher mobs are valid living targets");
        check(BloodMobPolicy.target(true,false,false,false,false,false,false,true,false),"Native hostile Blood mobs do not require a flying-head texture");
        check(!BloodMobPolicy.target(true,true,false,false,false,false,true,false,true),"Flying spawn armor stands are not living combat targets");
        check(!BloodMobPolicy.target(true,false,false,false,true,false,true,true,true),"The Watcher is excluded even with hostile entity type");
        check(!BloodMobPolicy.target(true,false,false,true,false,true,true,false,true),"Teammates are excluded");
        check(!BloodMobPolicy.target(true,false,false,false,false,true,false,false,false),"Unknown player NPCs are excluded");
        check(!BloodMobPolicy.target(false,false,false,false,false,true,true,false,false),"Dead Watcher mobs cannot be attacked");
    }

    private static BloodCampController waiting() {
        var controller = new BloodCampController();
        controller.start(0);
        controller.acknowledge(Phase.PILLAR, 1);
        controller.acknowledge(Phase.LOADOUT, 2);
        controller.acknowledge(Phase.FLUX, 3);
        return controller;
    }

    public static void main(String[] args) {
        checkInitialGroupPolicy();
        checkBloodMobTargets();
        var swap=new com.github.noamm9.untitled.autoclear.InventorySwapAcknowledgement(22,4,"axe:uuidA","sword:uuidB");
        check(!swap.confirmed("sword:uuidB","axe:uuidA"),"Local SWAP prediction alone is never server acknowledgement");
        check(!swap.menuSlot(1,40,"axe:uuidA")&&!swap.menuSlot(0,5,"axe:uuidA"),"Other windows and armor slots cannot confirm a bound swap");
        check(swap.menuSlot(0,22,"sword:uuidB")&&swap.confirmed("sword:uuidB","axe:uuidA"),"Authoritative source-only update confirms the observed successful swap");
        check(!swap.confirmed("axe:uuidA","axe:uuidA"),"Both live sides must reflect the swap");
        swap.menuSlot(0,40,"wrong:uuidC");
        check(!swap.confirmed("sword:uuidB","axe:uuidA"),"A contradictory destination packet invalidates source-only evidence");
        swap.menuSlot(0,40,"axe:uuidA");
        check(swap.confirmed("sword:uuidB","axe:uuidA"),"A later correct destination update can complete out-of-order evidence");
        var direct=new com.github.noamm9.untitled.autoclear.InventorySwapAcknowledgement(22,4,"axe:uuidA","<empty>");
        check(direct.inventorySlot(4,"axe:uuidA")&&direct.confirmed("<empty>","axe:uuidA"),"Direct player-inventory destination indexing is zero-based");
        check(!direct.inventorySlot(40,"axe:uuidA"),"Menu indexes are not valid direct inventory indexes");
        var emptied=new com.github.noamm9.untitled.autoclear.InventorySwapAcknowledgement(22,4,"axe:uuidA","<empty>");
        check(emptied.inventorySlot(22,"<empty>")&&emptied.confirmed("<empty>","axe:uuidA"),"An empty displaced slot can be confirmed by the server source update");
        var rejected=new com.github.noamm9.untitled.autoclear.InventorySwapAcknowledgement(22,4,"axe:uuidA","sword:uuidB");
        rejected.inventorySlot(22,"axe:uuidA");rejected.inventorySlot(4,"sword:uuidB");
        check(!rejected.confirmed("sword:uuidB","axe:uuidA"),"Server rejection cannot be hidden by a locally predicted successful swap");
        check(!rejected.confirmed("axe:uuidA","sword:uuidB"),"A rolled-back swap is never accepted");
        check(NativeBeamPolicy.clickCost(false)==1,"Air mage beam needs a swing only; rotation is already separately admitted");
        check(NativeBeamPolicy.clickCost(true)==2,"Native melee/block click reserves hit action plus swing");
        check(NativeBeamPolicy.waitForBudget(true,false),"Budget denial retains a valid queued attack");
        check(!NativeBeamPolicy.waitForBudget(false,false),"Invalid or canceled attack cannot retain a retry");
        check(!NativeBeamPolicy.waitForBudget(true,true),"Admitted native click dispatches once");
        var cycle=new CampCombatRotation();cycle.reset();
        check(cycle.point()==1&&!cycle.landed()&&cycle.shots()==0,"Each group must first travel to recorded combat point 1");
        check(!cycle.shot(),"A beam before server-confirmed arrival cannot count");
        cycle.arrived();check(cycle.shot()&&!cycle.needsNext(),"First dispatched beam remains at the confirmed point");
        check(cycle.shot()&&cycle.needsNext(),"Second dispatched beam requires repositioning");
        check(!cycle.shot(),"No third beam at the same landing");
        var stops=java.util.List.of(new CampCombatRotation.Stop(1,new Point(0,0,0)),new CampCombatRotation.Stop(2,new Point(20,0,0)),new CampCombatRotation.Stop(3,new Point(10,0,0)));
        check(CampCombatRotation.farthest(stops,java.util.List.of(new Point(0,0,0)),1)==2,"Pick the saved point farthest from the live mob");
        check(CampCombatRotation.farthest(stops,java.util.List.of(new Point(0,0,0),new Point(20,0,0)),1)==3,"Safety is distance to nearest mob, not average distance");
        check(CampCombatRotation.farthest(stops,java.util.List.of(new Point(10,0,0)),1)==2,"Current point cannot be selected as the next movement");
        check(CampCombatRotation.farthest(stops,java.util.List.of(),1)==-1,"No new combat target without live mobs");
        cycle.choose(2);check(!cycle.landed()&&cycle.shots()==0,"Reposition resets burst and requires arrival confirmation");
        cycle.arrived();cycle.shot();cycle.reposition();check(!cycle.landed()&&cycle.shots()==0,"Health recovery/knockback cannot inherit a partially dispatched burst");
        var waves=waiting();waves.timer(120L);waves.acknowledge(Phase.TIMER,5);waves.acknowledge(Phase.RAGNAROK,6);
        check(waves.phase()==Phase.INITIAL,"Ragnarock goes straight to point combat; no Gyro/Ice phases exist");
        waves.acknowledge(Phase.INITIAL,7);waves.acknowledge(Phase.PORTAL_WAIT,8);
        check(waves.resumeGroup(9)&&waves.phase()==Phase.INITIAL,"A new live group resumes point combat from portal waiting");
        check(!waves.resumeGroup(10),"Duplicate group detection cannot reset combat during a burst");
        check(!com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(4001,0,Long.MIN_VALUE),"Budget-delayed menu click does not consume equip acknowledgement timeout");
        check(!com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(9999,0,Long.MIN_VALUE),"Menu opening and admission have their own bounded window");
        check(com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(10000,0,Long.MIN_VALUE),"Unsent menu transaction cannot wait forever");
        check(!com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(12999,0,9000),"Late admitted equip receives a full four seconds for armor confirmation");
        check(com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(13000,0,9000),"Actual equip confirmation timeout is still enforced");
        check(com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(15000,0,14999),"Overall transaction remains bounded");
        var clicks=new BloodSpawnClickPolicy();
        check(!clicks.ready("head",2,1,false),"Wave spawn is not attacked before upstream timer threshold");
        check(clicks.ready("head",1,1,false),"Default upstream threshold permits one-tick-before-ready scheduling");
        check(clicks.ready("head",3,3.5,false),"Upstream ping-compensated threshold is respected");
        check(!clicks.ready("head",0,1,true),"Upstream already-clicked spawn cannot be clicked again");
        long queued=clicks.queue("head");
        check(!clicks.ready("other",0,1,false),"Only one delayed native click can be outstanding");
        clicks.cancelPending();
        check(!clicks.valid("head",queued),"Phase/stop invalidates a delayed callback");
        long second=clicks.queue("head");clicks.finish("head",queued,true);
        check(clicks.valid("head",second),"Stale callback cannot finish a newer queued action");
        clicks.finish("head",second,false);
        check(clicks.ready("head",0,1,false),"Canceled or budget-blocked clicks are not falsely recorded as sent");
        long third=clicks.queue("head");clicks.finish("head",third,true);
        check(!clicks.ready("head",-20,1,false),"A tracked spawn receives at most one queued native click");
        clicks.cancelPending();
        check(!clicks.ready("head",0,1,false),"Phase transitions preserve sent-spawn deduplication");
        clicks.reset();
        check(clicks.ready("head",0,1,false),"New run resets the spawn ledger");
        check(!clicks.ready("head",0,Double.NaN,false),"Invalid timing cannot issue attacks");
        check(FluxDeploymentPolicy.activeLabel("§5Overflux §e43s","OVERFLUX_POWER_ORB",3),"Observed active Overflux countdown confirms deployment");
        check(FluxDeploymentPolicy.activeLabel("Mana Flux Power Orb 59s","MANA_FLUX_POWER_ORB",5),"Mana Flux label variant");
        check(FluxDeploymentPolicy.activeLabel("Plasmaflux 60s","PLASMAFLUX_POWER_ORB",2),"Plasmaflux countdown");
        check(!FluxDeploymentPolicy.activeLabel("Overflux 43s","MANA_FLUX_POWER_ORB",2),"Wrong orb type cannot confirm");
        check(!FluxDeploymentPolicy.activeLabel("Overflux 0s","OVERFLUX_POWER_ORB",2),"Expired orb cannot confirm");
        check(!FluxDeploymentPolicy.activeLabel("Overflux 43s","OVERFLUX_POWER_ORB",6),"Distant orb cannot confirm");
        check(!FluxDeploymentPolicy.activeLabel("Player: Overflux 43s","OVERFLUX_POWER_ORB",2),"Unrelated text cannot confirm");
        check(!FluxDeploymentPolicy.activeLabel("Overflux","OVERFLUX_POWER_ORB",2),"Missing countdown cannot confirm");
        check(FluxDeploymentPolicy.confirmed(true,false,false),"Server countdown does not require item/deployed skull equality or actionbar");
        check(FluxDeploymentPolicy.confirmed(false,true,true),"Fresh texture plus mana remains valid fallback");
        check(!FluxDeploymentPolicy.confirmed(false,false,true),"Mana usage alone cannot confirm an orb");
        check(!FluxDeploymentPolicy.confirmed(false,true,false),"Unknown skull without countdown or mana is insufficient");
        check(!FluxDeploymentPolicy.timedOut(12000,10000)&&FluxDeploymentPolicy.timedOut(13001,10000),"Confirmation deadline measures from sent cast");
        check(!CampWandPolicy.equipped(99,0)&&CampWandPolicy.equipped(100,0),"Wand selection must settle before aiming/clicking");
        check(!CampWandPolicy.aimed(199,100)&&CampWandPolicy.aimed(200,100),"Server look settles separately from weapon selection");
        check(CampWandPolicy.cooldownRejected("This ability is on cooldown for 9s."),"Recognize actual incident cooldown message");
        check(!CampWandPolicy.cooldownRejected("Not enough mana")&&!CampWandPolicy.cooldownRejected(null),"Resource rejection stays separate from cooldown fallback");
        check(CampWandPolicy.acknowledged("§b-1,200 Mana (§6Gravity Storm§b)","Gravity Storm"),"Pinned Noamm colored actionbar format");
        check(CampWandPolicy.acknowledged("-25.5 Mana (Ice Spray)","Ice Spray"),"Fractional mana costs also confirm");
        check(!CampWandPolicy.acknowledged("-25 Mana (Ice Spray)","Gravity Storm"),"Another ability cannot confirm Gyro");
        check(!CampWandPolicy.acknowledged("NOT ENOUGH MANA","Ice Spray"),"A rejection cannot confirm a cast");
        var c=new BloodCampController();c.start(0);
        check(c.timer(100L)==TimerAction.WAIT,"timer cannot trigger preparation before pillar arrival");
        c.acknowledge(Phase.PILLAR,1);check(c.phase()==Phase.LOADOUT,"LCM starts immediately at confirmed pillar arrival");
        check(c.timer(100L)==TimerAction.WAIT,"loadout must finish before timer preparation");
        check(!c.acknowledge(Phase.FLUX,2),"flux cannot bypass loadout");
        c.acknowledge(Phase.LOADOUT,2);check(c.phase()==Phase.FLUX,"Confirmed LCM immediately starts flux deployment");
        check(c.timer(120L)==TimerAction.WAIT,"Timer cannot bypass unconfirmed flux");
        check(!c.acknowledge(Phase.TIMER,2),"Flux must confirm before the Ragnarock timer starts");
        c.acknowledge(Phase.FLUX,3);check(c.phase()==Phase.TIMER,"Confirmed early flux waits for six-second Ragnarock trigger");
        check(!c.acknowledge(Phase.TIMER,3),"Ragnarock cannot start before six-second threshold");
        check(c.timer(150L)==TimerAction.WAIT,"Early timer waits after flux is deployed");
        check(!c.requestEntry()&&!c.canConfirmEntry(true),"Travel before portal phase cannot claim boss/world success");
        check(c.timer(121L)==TimerAction.WAIT,"Above six seconds still waits");
        check(c.timer(118L)==TimerAction.PREPARE,"Crossing six seconds without equality triggers Ragnarock");
        check(c.timer(117L)==TimerAction.WAIT,"Ragnarock trigger is one-shot");
        check(!c.acknowledge(Phase.FLUX,3),"Old flux acknowledgement cannot bypass timer");
        c.acknowledge(Phase.TIMER,4);check(c.phase()==Phase.RAGNAROK,"Six-second threshold starts Ragnarock directly");
        check(!c.acknowledge(Phase.LOADOUT,4),"Old LCM acknowledgement cannot repeat flux");
        check(c.acknowledge(Phase.RAGNAROK, 5), "Ragnarock acknowledgement starts the initial group");
        c.encounter(true,true,false,8);check(c.phase()==Phase.PORTAL_WAIT,"initial group differs from encounter completion");
        check(!c.portal(true,"M7",300,true,9),"portal blocked before waiting-position arrival");
        c.acknowledge(Phase.PORTAL_WAIT,9);
        c.encounter(false,true,false,10);check(c.phase()==Phase.WAVES,"empty between waves is not blood completion");
        check(!c.portal(false,"M7",310,true,11),"high score never bypasses blood completion");
        c.encounter(false,false,true,12);check(c.phase()==Phase.SCORE,"positive Watcher confirmation permits score wait");
        check(!c.portal(true,null,300,true,13),"unknown floor waits");
        check(!c.portal(true,"M7",null,true,13),"unknown score waits");
        check(!c.portal(true,"M7",299,true,13),"below threshold waits");
        check(!c.portal(true,"M7",300,false,13),"portal readiness required");
        check(!c.portal(false,"M7",300,true,13),"completion revalidated at entry");
        check(c.portal(true,"M7",300,true,14),"already-high score enters immediately once ready");
        check(!c.canConfirmEntry(true),"score readiness while planning is not a portal-entry request");
        check(c.requestEntry(),"accepted portal movement records entry request");
        check(!c.requestEntry(),"portal movement request cannot repeat");
        check(!c.canConfirmEntry(false),"disconnect never proves entry");
        check(c.canConfirmEntry(true),"connected transition after entry request may finish");
        check(!c.portal(true,"M7",300,true,15),"entry request one-shot");
        c.acknowledge(Phase.ENTER,16);check(!c.active()&&c.phase()==Phase.DONE,"arrival finishes");
        for(char prefix:new char[]{'F','M'})for(int n=1;n<=7;n++)check(threshold(""+prefix+n)==(n<=3?270:300),"floor threshold "+prefix+n);
        for(String f:new String[]{"E","F0","M8","f7","7","F10",""})check(threshold(f)==-1,"unknown floor "+f);
        check(waiting().timer(119L)==TimerAction.LATE,"late start below threshold aborts");
        check(waiting().timer(120L)==TimerAction.PREPARE,"exact boundary supported");
        check(waiting().timer(null)==TimerAction.INVALID,"missing timer aborts");
        check(waiting().timer(-1L)==TimerAction.INVALID,"expired timer aborts");
        var reset=waiting();reset.timer(200L);check(reset.timer(300L)==TimerAction.INVALID,"timer reset aborts");
        var lag=waiting();lag.timer(130L);check(lag.timer(60L)==TimerAction.LATE,"severe tick skip cannot replay preparation");
        c.start(30);check(c.phase()==Phase.PILLAR&&c.timer(100L)==TimerAction.WAIT,"new run resets one-shot and still requires pillar/LCM first");
        check(!c.canConfirmEntry(true),"new run clears previous portal ownership");
        c.stop(false,31);check(!c.active()&&!c.acknowledge(Phase.PILLAR,32),"canceled actions cannot resume");
        check(!c.canConfirmEntry(true),"canceled run cannot claim a later world transition");
        // Round-trip real fractional player points and cell centers across all translated rotations.
        for(int r:new int[]{0,90,180,270})for(double ox:new double[]{-185,-89})for(double oz:new double[]{-185,-25}) {
            var local=new Point(3.125,69.5,17.875);var world=local.world(ox,oz,r);var back=world.relative(ox,oz,r);
            check(back.equals(local),"fractional transform roundtrip "+r);
            var cell=new Point(2.5,68.5,9.5).world(ox,oz,r);
            check(Math.abs(cell.x()-Math.floor(cell.x())-.5)<1e-9&&Math.abs(cell.z()-Math.floor(cell.z())-.5)<1e-9,"block centers remain centers");
        }
        check(new Point(2,0,3).rotate(90).equals(new Point(3,0,-2)),"matches Noamm rotate convention");
        check(!new Point(Double.NaN,0,0).finite(),"malformed profile coordinates rejected");
        // Round trips alone missed the old bug: compare continuous positions against independently
        // rotated integer CELL offsets plus .5, including different recording and replay rotations.
        for(int recordRotation:new int[]{0,90,180,270})for(int replayRotation:new int[]{0,90,180,270}) {
            Point cell=new Point(2,69.5,9);
            Point recordOffset=cell.rotate(360-recordRotation);
            Point recorded=new Point(-185+recordOffset.x()+.5,69.5,-89+recordOffset.z()+.5);
            Point local=recorded.relativeToBlockOrigin(-185,-89,recordRotation);
            check(local.equals(cell),"recorded cell center uses block-center origin "+recordRotation);
            Point replayOffset=cell.rotate(360-replayRotation);
            Point expected=new Point(-57+replayOffset.x()+.5,69.5,-153+replayOffset.z()+.5);
            check(local.worldFromBlockOrigin(-57,-153,replayRotation).equals(expected),"rotated replay stays in intended CELL "+recordRotation+" -> "+replayRotation);
            Point precise=new Point(recorded.x()+.125,recorded.y(),recorded.z()-.125);
            Point relative=precise.relativeToBlockOrigin(-185,-89,recordRotation);
            check(relative.worldFromBlockOrigin(-185,-89,recordRotation).equals(precise),"center-origin roundtrip retains fractional feet "+recordRotation);
        }
        System.out.println("Blood Camp: "+checks+" sequencing, timer, floor and coordinate checks passed");
    }
}
