package com.github.noamm9.untitled.bloodcamp;

import java.util.HashSet;

/** One queued click per tracked spawn, invalidated by every stop/phase/world transition. */
public final class BloodSpawnClickPolicy {
    private final HashSet<String> clicked=new HashSet<>();
    private String pending;private long generation;
    public boolean ready(String key,long ticks,double threshold,boolean upstreamClicked) {
        return pending==null&&!upstreamClicked&&!clicked.contains(key)&&Double.isFinite(threshold)&&ticks<=threshold;
    }
    public long queue(String key){if(pending!=null||clicked.contains(key))throw new IllegalStateException("Spawn click already queued");pending=key;return generation;}
    public boolean pending(){return pending!=null;}
    public boolean valid(String key,long token){return generation==token&&key.equals(pending);}
    public void finish(String key,long token,boolean sent){if(!valid(key,token))return;if(sent)clicked.add(key);pending=null;}
    public void cancelPending(){generation++;pending=null;}
    public void reset(){cancelPending();clicked.clear();}
}
