package com.github.noamm9.untitled.autoclear;

/** Exact server success texts observed in this instance; never infer equip success from a click. */
public final class LoadoutAcknowledgement {
    public static boolean matches(String text,int slot) {
        if(text==null||slot<1||slot>9)return false;
        String plain=DungeonClearPolicy.plain(text);
        return plain.equals("You equipped Loadout "+slot+"!")||plain.equals("Loadout "+slot+" is already equipped!");
    }
}
