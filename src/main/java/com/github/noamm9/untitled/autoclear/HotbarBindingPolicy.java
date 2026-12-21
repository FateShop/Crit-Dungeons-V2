package com.github.noamm9.untitled.autoclear;

import java.util.Map;

public final class HotbarBindingPolicy {
    public static int destination(int inventorySlot,Map<?,?> bindings) {
        if(inventorySlot<9||inventorySlot>35||bindings==null)return -1;
        for(var entry:bindings.entrySet()) {
            if(entry.getKey() instanceof Number key&&key.intValue()==inventorySlot&&entry.getValue() instanceof Number value) {
                int slot=value.intValue();return slot>=36&&slot<=44?slot-36:-1;
            }
        }
        return -1;
    }
}
