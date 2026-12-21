package com.github.noamm9.untitled.dev;

import java.util.Locale;

public final class MortMenuPolicy {
    private static String plain(String text){return text==null?"":text.replaceAll("§.","").toLowerCase(Locale.ROOT).strip();}
    public static boolean master(String title,String name) {
        String t=plain(title),n=plain(name);
        return (t.contains("catacombs")||t.contains("dungeon"))&&n.contains("master")&&!n.contains("floor")&&(n.contains("mode")||n.contains("catacombs"));
    }
    public static boolean floorThree(String title,String name) {
        String t=plain(title),n=plain(name);
        boolean master=t.contains("master")||n.startsWith("mm ")||n.contains("master mode");
        return master&&(t.contains("master")||t.contains("catacombs")||t.contains("dungeon"))&&n.matches(".*\\bfloor\\s+(?:iii|3)\\b.*");
    }
    public static boolean confirm(String title,String name) {
        String t=plain(title),n=plain(name);
        return (t.contains("confirm")||t.contains("catacombs")||t.contains("dungeon"))&&
            (n.equals("confirm")||n.equals("confirm entry")||n.equals("enter dungeon")||n.equals("start dungeon"));
    }
    public static boolean confirm(String title,String name,java.util.List<String> lore) {
        if(confirm(title,name))return true;
        String text=plain(String.join(" ",lore));
        return plain(title).equals("undersized party!")&&plain(name).equals("undersized party!")&&
            text.contains("click to play anyway")&&text.contains("your party:")&&text.contains("solo");
    }
}
