package com.github.noamm9.untitled.autoclear;

public final class DungeonOpenerControllerTest {
    private static void check(boolean value){if(!value)throw new AssertionError("Dungeon opener sequencing failed");}
    public static void run() {
        // Selected/equipable tooltip variants supplied from the real Loadouts menu.
        var selected=java.util.List.of("Aqua Affinity", "Helmet: Necrotic Wither Goggles", "Chestplate: Loving Storm's Chestplate",
            "Leggings: Necrotic Storm's Leggings", "Boots: Necrotic Storm's Boots", "Pet: [Lvl 200] Golden Dragon",
            "Power Stone: Sighted", "Tuning Template Slot: 2", "Favored Bait: None", "§eRight-click to edit");
        check(LoadoutMenuState.classify("§aLoadout 3",selected,3)==LoadoutMenuState.State.SELECTED);
        var equipable=new java.util.ArrayList<>(selected);equipable.add("§eLeft-click to equip!");
        check(LoadoutMenuState.classify("Loadout 3",equipable,3)==LoadoutMenuState.State.EQUIPABLE);
        check(LoadoutMenuState.classify("Loadout 1",selected,3)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutMenuState.classify("Loadout 3",java.util.List.of("Right-click to edit"),3)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutMenuState.classify("Loadout 3",java.util.List.of("Locked!"),3)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutMenuState.classify("Loadout 3",java.util.List.of(),3)==LoadoutMenuState.State.UNKNOWN);
        var partial=new java.util.ArrayList<>(selected);partial.remove("Favored Bait: None");
        check(LoadoutMenuState.classify("Loadout 3",partial,3)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutMenuState.classify(null,selected,3)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutMenuState.classify("Loadout 3",selected,0)==LoadoutMenuState.State.UNKNOWN);
        check(LoadoutAcknowledgement.matches("You equipped Loadout 1!",1));
        check(LoadoutAcknowledgement.matches("§aYou equipped Loadout 1!",1));
        check(LoadoutAcknowledgement.matches("Loadout 3 is already equipped!",3));
        check(!LoadoutAcknowledgement.matches("You equipped Loadout 2!",1));
        check(!LoadoutAcknowledgement.matches("Player: You equipped Loadout 1!",1));
        check(!LoadoutAcknowledgement.matches("You equipped Loadout 10!",1));
        check(!LoadoutAcknowledgement.matches("You equipped Loadout 1!",0));
        check(!DungeonOpenerController.loadoutConfirmed(false,true,true,3,3));
        check(DungeonOpenerController.loadoutConfirmed(true,false,false,3,3));
        check(!DungeonOpenerController.loadoutConfirmed(true,false,false,3,2));
        check(!DungeonOpenerController.loadoutConfirmed(true,false,false,3,-1));
        check(DungeonOpenerController.loadoutConfirmed(true,true,false,3,-1));
        check(DungeonOpenerController.loadoutConfirmed(true,false,true,3,-1));
        var c=new DungeonOpenerController();
        check(c.start());check(!c.start());check(c.active());
        check(c.phase()==DungeonOpenerController.Phase.LOADOUT);
        c.equipped();check(!c.active());check(c.phase()==DungeonOpenerController.Phase.DONE);check(!c.start());
        c.equipped();check(!c.active());
        c.reset();check(c.start());c.stop();check(!c.start());check(!c.active());
        c.reset();check(c.start());check(c.phase()==DungeonOpenerController.Phase.LOADOUT);
        System.out.println("Dungeon start: loadout-only completion without forward casts, one-shot/cancel/reset and acknowledgement checks passed");
    }
}
