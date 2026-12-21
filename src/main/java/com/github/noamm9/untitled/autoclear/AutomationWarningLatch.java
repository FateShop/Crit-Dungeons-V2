package com.github.noamm9.untitled.autoclear;

import java.util.Locale;

/** Sticky for the client session; world transitions do not authorize automatic retries. */
public final class AutomationWarningLatch {
    private String reason="";
    public static String warning(String text){
        if(text==null)return null;
        String value=DungeonClearPolicy.plain(text).trim();String lower=value.toLowerCase(Locale.ROOT);
        return lower.startsWith("we have detected badly behaving modifications")||lower.startsWith("sending packets too fast")||lower.startsWith("a kick occurred in your connection")?value:null;
    }
    public synchronized boolean trip(String text){String warning=warning(text);if(warning==null||!reason.isEmpty())return false;reason=warning;return true;}
    public synchronized boolean blocked(){return !reason.isEmpty();}
    public synchronized String reason(){return reason;}
    public synchronized void reset(){reason="";}
}
