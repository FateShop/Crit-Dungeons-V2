package com.github.noamm9.untitled.etherwarp.core;

import java.util.EnumMap;
import java.util.Locale;

/** One logical action per group per client tick. Movement/protocol packets are independent. */
public final class ActionTickPolicy {
    public enum Group { HOTBAR, LEFT_CLICK, RIGHT_CLICK, INVENTORY, COMMAND }
    private final EnumMap<Group,Long> used=new EnumMap<>(Group.class);
    public synchronized boolean ready(Group group,long tick) {
        if(group==null)return true;
        if(used.getOrDefault(group,Long.MIN_VALUE)==tick)return false;
        if(group==Group.LEFT_CLICK||group==Group.RIGHT_CLICK)
            return used.getOrDefault(Group.HOTBAR,Long.MIN_VALUE)!=tick;
        if(group==Group.HOTBAR)
            return used.getOrDefault(Group.LEFT_CLICK,Long.MIN_VALUE)!=tick&&used.getOrDefault(Group.RIGHT_CLICK,Long.MIN_VALUE)!=tick;
        return true;
    }
    public synchronized void record(Group group,long tick){if(group!=null)used.put(group,tick);}
    public synchronized void reset(){used.clear();}
    public static boolean tickExempt(String action) {
        String name=action.toLowerCase(Locale.ROOT);
        return name.startsWith("etherwarp ")||name.startsWith("speculative ");
    }
    public static Group classify(String action) {
        if(tickExempt(action))return null;
        String name=action.toLowerCase(Locale.ROOT);
        if(name.contains("inventory")||name.contains("loadout click")||name.contains("leap menu"))return Group.INVENTORY;
        if(name.contains("command")||name.equals("blood loadout"))return Group.COMMAND;
        if(name.contains("equip")||name.contains("weapon switch")||name.contains("restore tool")||name.contains("restore auto-clear")||name.contains("travel item")||name.contains("movement tool")||name.contains("map weapon"))return Group.HOTBAR;
        if(name.contains("mage beam")||name.equals("finish dungeon breaker route action"))return Group.LEFT_CLICK;
        if(name.contains("wither impact")||name.contains("ice spray")||name.equals("door click")||name.equals("etherwarp use")||name.equals("speculative use")||name.contains("open door opener"))return Group.RIGHT_CLICK;
        return null;
    }
}
