package com.github.noamm9.untitled.bloodcamp;

import com.github.noamm9.untitled.autoclear.DungeonClearPolicy;
import java.util.regex.Pattern;

/** Server entity countdown is deployment evidence; a mana message alone is not. */
public final class FluxDeploymentPolicy {
    public static boolean activeLabel(String name,String itemId,double distance) {
        if(name==null||itemId==null||!Double.isFinite(distance)||distance>5||distance<0)return false;
        String orb=switch(itemId) {
            case "OVERFLUX_POWER_ORB" -> "Overflux";
            case "PLASMAFLUX_POWER_ORB" -> "Plasmaflux";
            case "MANA_FLUX_POWER_ORB" -> "Mana Flux";
            default -> null;
        };
        if(orb==null)return false;
        var match=Pattern.compile("^"+Pattern.quote(orb)+"(?: Power Orb)?\\s+(\\d{1,3})s$",Pattern.CASE_INSENSITIVE)
            .matcher(DungeonClearPolicy.plain(name).trim());
        // Enough remaining lifetime to cover the following preparation sequence.
        return match.matches()&&Integer.parseInt(match.group(1))>=8;
    }
    public static boolean confirmed(boolean activeLabel,boolean freshMatchingTexture,boolean manaAcknowledged) {
        return activeLabel||(freshMatchingTexture&&manaAcknowledged);
    }
    public static boolean timedOut(long now,long sentAt) { return now-sentAt>3000; }
}
