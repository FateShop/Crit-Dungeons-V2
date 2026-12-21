package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Pure preflight: no queue mutation or item-use packets until the whole chain is validated. */
public final class EtherwarpChainPreflight {
    public static List<Aim> validate(List<Aim> route,int first,Vec source,EtherwarpWorldSnapshot world,
                                     EtherwarpRules rules,BooleanSupplier stop) {
        if(first<0||first>=route.size()||route.size()-first>64) throw new IllegalArgumentException("Invalid speculative route size/start");
        var result=new ArrayList<>(route);
        var targeting=new EtherwarpTargeting();
        Vec feet=source;
        for(int i=first;i<route.size();i++) {
            Result checked=targeting.revalidateAim(feet,route.get(i),world,rules,stop);
            Aim aim=checked.aim();
            if(aim==null) throw new IllegalStateException("Cannot predict hop "+(i+1)+" to "+route.get(i).target()+
                " from "+feet+": "+checked.reason()+" ("+checked.rays()+" rays)");
            if(i+1<route.size()&&!EtherwarpChainPolicy.stableSupport(aim.target(),world))
                throw new IllegalStateException("Intermediate hop "+(i+1)+" has partial-height support; confirm its settled position before continuing");
            Vec landing=aim.landing().add(new Vec(0,.05,0));
            result.set(i,new Aim(aim.target(),aim.point(),aim.rotation(),landing,aim.sourceEye()));
            feet=landing;
        }
        return List.copyOf(result);
    }
}
