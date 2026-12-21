package com.github.noamm9.untitled.autoclear;

/** Global wand cooldown survives target changes. Ability acknowledgement is not proof of a frozen mob. */
public final class MinibossIceController {
    private long readyAt;
    private long sentAt;
    private int target=-1;
    private int followupTarget=-1;
    public static boolean wand(String id){return "ICE_SPRAY_WAND".equals(id)||"STARRED_ICE_SPRAY_WAND".equals(id);}
    public static boolean keepRecent(long now,long lastSeen,boolean sameEntity,boolean alive,boolean sameRoom) {
        return now>=lastSeen&&now-lastSeen<=750&&sameEntity&&alive&&sameRoom;
    }
    public boolean ready(long now,boolean pendingTeleport,boolean inRange,boolean visible,boolean mana,boolean clientCooldown) {
        return now>=readyAt&&!pendingTeleport&&inRange&&visible&&mana&&!clientCooldown;
    }
    public void sent(long now,long cooldown,int target) {
        if(cooldown<100||cooldown>60000)throw new IllegalArgumentException("Invalid spray cooldown");
        readyAt=now+cooldown;sentAt=now;this.target=target;followupTarget=target;
    }
    public int acknowledge(long now) {
        if(target<0||now-sentAt>1500)return -1;
        int id=target;target=-1;return id;
    }
    /** One bounded attack opportunity after spraying, independent of ability acknowledgement. */
    public int followup(long now) {
        if(now<sentAt||now-sentAt>1200)followupTarget=-1;
        return followupTarget;
    }
    public void finishFollowup(){followupTarget=-1;}
    public void clearPending(){target=-1;finishFollowup();}
    public void reset(){readyAt=0;clearPending();}
}
