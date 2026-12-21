package com.github.noamm9.untitled.autoclear;

/** One loadout-only start per dungeon; opening teleports removed at the user's request. */
public final class DungeonOpenerController {
    public enum Phase { IDLE, LOADOUT, DONE, STOPPED }
    private Phase phase=Phase.IDLE;
    private boolean consumed;
    public Phase phase(){return phase;}
    public boolean active(){return phase==Phase.LOADOUT;}
    /** An already-equipped acknowledgement is valid only after our click and for our requested slot. */
    public static boolean loadoutConfirmed(boolean clicked,boolean inventory,boolean armorComplete,int requested,int alreadyEquipped) {
        return clicked&&(inventory||armorComplete||requested==alreadyEquipped);
    }
    public boolean start(){if(consumed)return false;consumed=true;phase=Phase.LOADOUT;return true;}
    public void equipped(){if(phase==Phase.LOADOUT)phase=Phase.DONE;}
    public void stop(){if(active())phase=Phase.STOPPED;}
    public void reset(){phase=Phase.IDLE;consumed=false;}
}
