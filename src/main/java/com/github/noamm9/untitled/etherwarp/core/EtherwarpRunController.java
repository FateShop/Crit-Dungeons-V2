package com.github.noamm9.untitled.etherwarp.core;

import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** One outstanding item use at a time. Only a server position acknowledgement advances a run. */
public final class EtherwarpRunController {
    public enum Action { PREPARE, SEND, WAIT, ADVANCE, FINISHED, FAILED }
    private enum Phase { IDLE, READY, PREPARING, WAITING, COOLDOWN }
    private Phase phase=Phase.IDLE;
    private int step,total,initialStep;
    private long changedAt;
    private Vec expected;
    private String reason="";
    private final long timeoutMillis,intervalMillis;
    public EtherwarpRunController(long timeoutMillis,long intervalMillis) {
        if(timeoutMillis<1||intervalMillis<0)throw new IllegalArgumentException("Invalid run timing");
        this.timeoutMillis=timeoutMillis;this.intervalMillis=intervalMillis;
    }
    public void start(int total,int step,long now) {
        if(total<=step||step<0)throw new IllegalArgumentException("No remaining steps");
        this.total=total;this.step=step;initialStep=step;changedAt=now;reason="";expected=null;phase=Phase.READY;
    }
    public boolean active(){return phase!=Phase.IDLE;}
    public boolean waiting(){return phase==Phase.WAITING;}
    public boolean canReplanBeforeUse(){return phase==Phase.READY||phase==Phase.PREPARING;}
    public int step(){return step;}
    public String reason(){return reason;}
    public Action poll(long now) {
        if(phase==Phase.IDLE)return reason.isEmpty()?Action.FINISHED:Action.FAILED;
        if(phase==Phase.READY)return Action.PREPARE;
        if(phase==Phase.PREPARING)return now-changedAt>=preparationMillis()?Action.SEND:Action.WAIT;
        if(phase==Phase.WAITING){
            if(now-changedAt>=timeoutMillis){stop("No server landing confirmation; stopped without retrying");return Action.FAILED;}
            return Action.WAIT;
        }
        if(now-changedAt<intervalMillis)return Action.WAIT;
        step++;expected=null;
        if(step>=total){phase=Phase.IDLE;return Action.FINISHED;}
        phase=Phase.READY;return Action.ADVANCE;
    }
    public void prepared(long now) {
        if(phase!=Phase.READY)throw new IllegalStateException("Run is not ready to prepare");
        changedAt=now;phase=Phase.PREPARING;
    }
    public void sent(Vec expected,long now) {
        if(phase!=Phase.PREPARING||now-changedAt<preparationMillis())throw new IllegalStateException("Sneak/look preparation is not settled or a use is pending");
        this.expected=expected;changedAt=now;phase=Phase.WAITING;
    }
    public void confirm(Vec serverPosition,long now) {
        if(phase!=Phase.WAITING)return;
        double horizontal=Math.hypot(serverPosition.x()-expected.x(),serverPosition.z()-expected.z());
        if(horizontal>.4||Math.abs(serverPosition.y()-expected.y())>.25){stop("Server landing differs from route; recalculate");return;}
        phase=Phase.COOLDOWN;changedAt=now;
    }
    public void stop(String reason){this.reason=reason;expected=null;phase=Phase.IDLE;}
    private long preparationMillis(){return step==initialStep?EtherwarpChainPolicy.PREPARATION_MS:0;}
}
