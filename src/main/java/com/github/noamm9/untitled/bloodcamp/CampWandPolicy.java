package com.github.noamm9.untitled.bloodcamp;

import com.github.noamm9.untitled.autoclear.DungeonClearPolicy;
import java.util.regex.Pattern;

public final class CampWandPolicy {
    public static boolean equipped(long now,long selectedAt) {return now-selectedAt>=100;}
    public static boolean aimed(long now,long aimedAt) {return now-aimedAt>=100;}
    public static boolean cooldownRejected(String text) {
        return text != null && DungeonClearPolicy.plain(text).toLowerCase(java.util.Locale.ROOT).contains("on cooldown");
    }
    public static boolean acknowledged(String text,String ability) {
        if(text==null||ability==null)return false;
        String plain=DungeonClearPolicy.plain(text).replace('\u00a0',' ').replaceAll("\\s+"," ");
        return Pattern.compile("-[\\d,]+(?:\\.\\d+)? Mana \\("+Pattern.quote(ability)+"\\)").matcher(plain).find();
    }
}
