package com.github.noamm9.untitled.etherwarp.core;

import java.util.ArrayDeque;

/** Conservative addon-use pacing across route boundaries, not a published server limit. */
public final class EtherwarpSendPacer {
    public static final long MIN_INTERVAL_MS=300, WINDOW_MS=5000;
    public static final int MAX_USES=8;
    private final ArrayDeque<Long> uses=new ArrayDeque<>();
    private void prune(long now){while(!uses.isEmpty()&&now-uses.peekFirst()>=WINDOW_MS)uses.removeFirst();}
    public synchronized long waitMillis(long now){
        prune(now);long wait=uses.isEmpty()?0:Math.max(0,MIN_INTERVAL_MS-(now-uses.peekLast()));
        if(uses.size()>=MAX_USES)wait=Math.max(wait,WINDOW_MS-(now-uses.peekFirst()));
        return wait;
    }
    public synchronized boolean ready(long now,int pending){return pending==0&&waitMillis(now)==0;}
    public synchronized boolean commit(long now){if(waitMillis(now)>0)return false;uses.addLast(now);return true;}
    public synchronized void reset(){uses.clear();}
}
