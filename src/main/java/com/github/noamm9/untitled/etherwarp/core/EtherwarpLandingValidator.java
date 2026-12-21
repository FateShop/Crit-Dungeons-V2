package com.github.noamm9.untitled.etherwarp.core;

import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

public final class EtherwarpLandingValidator {
    public record Landing(Vec feet,String rejection) { public boolean valid(){return feet!=null;} }
    public Landing validate(Block target,EtherwarpWorldSnapshot world,EtherwarpRules rules) {
        var cell=world.get(target);
        if(!cell.known()) return new Landing(null,"Unloaded or outside snapshot");
        if(cell.slime())return new Landing(null,"Slime landing blacklisted");
        if(cell.carpet()||world.get(target.above(1)).carpet()) return new Landing(null,"Carpet landing blacklisted");
        if(cell.collision().isEmpty()) return new Landing(null,"No collision surface (air, fluid, or decoration); select the support block beneath the desired feet position");
        if(cell.passable()) return new Landing(null,"Block is ignored by the configured Etherwarp targeting rules");
        // Center of the player must be supported, including on slabs and multipart shapes.
        double top=cell.collision().stream().filter(b->b.x0()<=.5&&b.x1()>=.5&&b.z0()<=.5&&b.z1()>=.5)
            .mapToDouble(Box::y1).max().orElse(Double.NaN);
        if(!Double.isFinite(top)||top<=0) return new Landing(null,"No center support");
        if(!rules.includeHalfBlocks() && Math.abs(top-Math.rint(top))>1e-7) return new Landing(null,"Partial-height targets disabled");
        double y=target.y()+(rules.surfaceLanding()?top:Math.max(1,Math.ceil(top)));
        Vec feet=new Vec(target.x()+.5,y,target.z()+.5);
        double w=rules.playerWidth()/2;
        Box body=new Box(feet.x()-w,y+1e-6,feet.z()-w,feet.x()+w,y+rules.playerHeight(),feet.z()+w);
        if(world.landingExcluded(body))return new Landing(null,"NPC landing exclusion");
        // Upstream checks two whole cells even for a crouched player. Also check real body collision.
        int base=target.y()+(int)Math.max(1,Math.ceil(top));
        for(int cy=base;cy<=base+1;cy++) {
            var c=world.get(new Block(target.x(),cy,target.z()));
            if(!c.known()) return new Landing(null,"Unknown headroom");
            if(c.clearanceBlocked()) return new Landing(null,"Upstream headroom rejected");
        }
        for(int x=(int)Math.floor(body.x0());x<=Math.floor(body.x1());x++)
            for(int z=(int)Math.floor(body.z0());z<=Math.floor(body.z1());z++)
                for(int cy=(int)Math.floor(body.y0());cy<=Math.floor(body.y1());cy++) {
                    Block p=new Block(x,cy,z);var c=world.get(p);
                    if(!c.known()) return new Landing(null,"Unknown player clearance");
                    for(Box b:c.collision()) if(body.overlaps(b.move(p.origin()))) return new Landing(null,"Player collision");
                }
        return new Landing(feet,null);
    }
}
