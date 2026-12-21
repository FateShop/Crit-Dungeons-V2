package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;
import static com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.*;

/** Section identities along aiming segments and destination clearance; unrelated cache changes do not matter. */
public final class EtherwarpRouteGuard {
    private final Map<Block,Object> dependencies=new HashMap<>();
    public EtherwarpRouteGuard(EtherwarpWorldSnapshot world,List<Aim> steps){
        for(Aim aim:steps){
            Vec a=aim.sourceEye(),b=aim.point();Vec delta=b.sub(a);double length=delta.length();
            Vec direction=length>0?delta.scale(1/length):new Vec(0,0,1);
            Block min=EtherwarpWorldSnapshot.sectionKey(new Block((int)Math.floor(Math.min(a.x(),b.x())-1),(int)Math.floor(Math.min(a.y(),b.y())-1),(int)Math.floor(Math.min(a.z(),b.z())-1)));
            Block max=EtherwarpWorldSnapshot.sectionKey(new Block((int)Math.ceil(Math.max(a.x(),b.x())+1),(int)Math.ceil(Math.max(a.y(),b.y())+1),(int)Math.ceil(Math.max(a.z(),b.z())+1)));
            for(int x=min.x();x<=max.x();x++)for(int y=min.y();y<=max.y();y++)for(int z=min.z();z<=max.z();z++){
                Box bounds=new Box(x*16-1,y*16-1,z*16-1,x*16+17,y*16+17,z*16+17);
                if(Double.isFinite(bounds.hit(a,direction,length)))add(world,new Block(x,y,z));
            }
            // Clearance/support at boundaries, including neighboring context-dependent shapes.
            Block feet=Block.at(aim.landing());
            for(int x=feet.x()-1;x<=feet.x()+1;x++)for(int y=aim.target().y()-1;y<=feet.y()+2;y++)for(int z=feet.z()-1;z<=feet.z()+1;z++)
                add(world,EtherwarpWorldSnapshot.sectionKey(new Block(x,y,z)));
        }
    }
    private void add(EtherwarpWorldSnapshot world,Block key){dependencies.put(key,world.sectionIdentity(key));}
    public boolean changed(EtherwarpWorldSnapshot latest){
        for(var entry:dependencies.entrySet())if(latest.sectionIdentity(entry.getKey())!=entry.getValue())return true;
        return false;
    }
    public List<Block> missingSections(EtherwarpWorldSnapshot latest){
        var missing=new ArrayList<Block>();
        for(var entry:dependencies.entrySet())if(entry.getValue()!=null&&latest.sectionIdentity(entry.getKey())==null)missing.add(entry.getKey());
        return missing;
    }
    public static boolean validate(List<Aim> steps,EtherwarpWorldSnapshot world,EtherwarpRules rules){
        var targeting=new EtherwarpTargeting();var landing=new EtherwarpLandingValidator();
        for(Aim aim:steps){
            var hit=targeting.trace(aim.sourceEye(),aim.rotation().direction(),world,rules);
            var destination=landing.validate(aim.target(),world,rules);
            if(hit.unknown()||!aim.target().equals(hit.block())||!destination.valid()||destination.feet().distance(aim.landing())>.01)return false;
        }
        return true;
    }
}
