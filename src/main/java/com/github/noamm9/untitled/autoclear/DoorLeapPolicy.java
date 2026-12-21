package com.github.noamm9.untitled.autoclear;

import java.util.regex.Pattern;

public final class DoorLeapPolicy {
    // Same door-open message shape as pinned DungeonListener; the target still comes from lastDoorOpener.
    private static final Pattern OPEN=Pattern.compile("^(?:\\[.+?] )?(\\w+) opened a WITHER door!$");
    public static String opener(String text) {
        if(text==null)return null;
        var match=OPEN.matcher(DungeonClearPolicy.plain(text));
        return match.matches()?match.group(1):null;
    }
    public static boolean eligible(String self,String teammate,boolean dead,long age,boolean ahead,
                                   boolean hasInfiniteLeap,boolean pendingMovement,boolean switchingLoadout) {
        return self!=null&&teammate!=null&&!self.equals(teammate)&&!dead&&age>=0&&age<=120000&&ahead
            &&hasInfiniteLeap&&!pendingMovement&&!switchingLoadout;
    }
    public static boolean confirmed(boolean positionReceived,boolean messageReceived,boolean inTargetRoom) {
        return positionReceived&&(messageReceived||inTargetRoom);
    }
}
