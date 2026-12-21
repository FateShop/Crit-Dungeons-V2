package com.github.noamm9.untitled.autoclear;

/** Fresh authoritative evidence for either half of a vanilla inventory SWAP. */
public final class InventorySwapAcknowledgement {
    private final int source,destination;
    private final String target,displaced;
    private String serverSource,serverDestination;
    public InventorySwapAcknowledgement(int source,int destination,String target,String displaced) {
        if(source<9||source>35||destination<0||destination>8||target==null||displaced==null)throw new IllegalArgumentException("Invalid bound inventory swap");
        this.source=source;this.destination=destination;this.target=target;this.displaced=displaced;
    }
    public boolean inventorySlot(int slot,String item) {
        if(slot==source){serverSource=item;return true;}
        if(slot==destination){serverDestination=item;return true;}
        return false;
    }
    public boolean menuSlot(int containerId,int slot,String item) {
        if(containerId!=0)return false;
        if(slot==source){serverSource=item;return true;}
        if(slot==36+destination){serverDestination=item;return true;}
        return false;
    }
    public boolean confirmed(String liveSource,String liveDestination) {
        boolean sourceEvidence=displaced.equals(serverSource),destinationEvidence=target.equals(serverDestination);
        return (sourceEvidence||destinationEvidence)&&(serverSource==null||sourceEvidence)&&(serverDestination==null||destinationEvidence)
            &&displaced.equals(liveSource)&&target.equals(liveDestination);
    }
    public String summary(){return "serverSource="+serverSource+" serverDestination="+serverDestination+" expectedSource="+displaced+" expectedDestination="+target;}
}
