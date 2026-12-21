package com.github.noamm9.untitled.etherwarp.core;

import java.util.Objects;

/** Stable item identity/capability, deliberately independent of server-refreshed lore and other presentation data. */
public final class EtherwarpItemGuard {
    public record Identity(String minecraftItem,String skyblockId,String uuid,double range) {}
    public static String rejection(int expectedSlot,int actualSlot,Identity expected,Identity actual) {
        if(expectedSlot!=actualSlot)return "Selected hotbar slot changed";
        if(actual==null||expected==null||actual.skyblockId().isEmpty())return "Etherwarp item is missing";
        if(!Objects.equals(expected.minecraftItem(),actual.minecraftItem())||!Objects.equals(expected.skyblockId(),actual.skyblockId())||
            !Objects.equals(expected.uuid(),actual.uuid()))return "Etherwarp item identity changed";
        if(!Double.isFinite(actual.range())||Math.abs(expected.range()-actual.range())>1e-6)return "Etherwarp capability/range changed";
        return null;
    }
}
