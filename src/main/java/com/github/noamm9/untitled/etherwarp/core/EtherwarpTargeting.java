package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Unit-ray voxel DDA plus real shape intersections; never calls the mutable client world. */
public final class EtherwarpTargeting {
    public record Aim(Block target,Vec point,Rotation rotation,Vec landing,Vec sourceEye) {}
    public record Result(Aim aim,String reason,int rays) {}
    public record Hit(Block block,Vec point,boolean unknown) {}
    private final EtherwarpLandingValidator landings=new EtherwarpLandingValidator();

    public Hit trace(Vec eye,Vec direction,EtherwarpWorldSnapshot world,EtherwarpRules rules) {
        Block start=Block.at(eye);int[] c={start.x(),start.y(),start.z()},step=new int[3];
        double[] next=new double[3],delta=new double[3];
        for(int a=0;a<3;a++) {
            double d=direction.axis(a);
            step[a]=d>0?1:d<0?-1:0;
            delta[a]=step[a]==0?Double.POSITIVE_INFINITY:Math.abs(1/d);
            next[a]=step[a]==0?Double.POSITIVE_INFINITY:((c[a]+(step[a]>0?1:0))-eye.axis(a))/d;
        }
        double entered=0;
        for(int count=0;count<1024&&entered<=rules.range()+1e-9;count++) {
            Block pos=new Block(c[0],c[1],c[2]);var cell=world.get(pos);
            if(!cell.known()) return new Hit(pos,null,true);
            if(!cell.passable()) {
                double hit=entered;
                if(rules.shapeTargeting()) {
                    hit=Double.POSITIVE_INFINITY;
                    for(Box b:cell.outline()) hit=Math.min(hit,b.move(pos.origin()).hit(eye,direction,rules.range()));
                }
                if(Double.isFinite(hit)&&hit<=rules.range()+1e-9) return new Hit(pos,eye.add(direction.scale(hit)),false);
            }
            // Same tie ordering as the pinned helper: X, then Y, then Z.
            int a=next[0]<=next[1]&&next[0]<=next[2]?0:next[1]<=next[2]?1:2;
            entered=next[a]; c[a]+=step[a];next[a]+=delta[a];
        }
        return new Hit(null,null,false);
    }

    /** Recheck a planner witness at the execution eye before spending the normal discovery budget. */
    public Result revalidateAim(Vec feet,Aim original,EtherwarpWorldSnapshot world,EtherwarpRules rules,BooleanSupplier stop) {
        if(stop.getAsBoolean()) return new Result(null,"Search interrupted",0);
        var landing=landings.validate(original.target(),world,rules);
        if(!landing.valid()) return new Result(null,landing.rejection(),0);
        Vec eye=rules.eyeAt(feet);
        Vec inside=original.point().add(original.target().origin().add(new Vec(.5,.5,.5)).sub(original.point()).scale(1e-4));
        Rotation[] witnesses={original.rotation(),Geometry.aim(eye,original.point()),Geometry.aim(eye,inside)};
        int rays=0;
        for(Rotation rotation:witnesses) {
            if(stop.getAsBoolean()) return new Result(null,"Search interrupted",rays);
            Hit hit=trace(eye,rotation.direction(),world,rules);rays++;
            if(!hit.unknown()&&original.target().equals(hit.block()))
                return new Result(new Aim(original.target(),hit.point(),rotation,landing.feet(),eye),null,rays);
        }
        Result found=findValidEtherwarpAim(feet,original.target(),world,rules,stop);
        return new Result(found.aim(),found.reason(),rays+found.rays());
    }

    public Result findValidEtherwarpAim(Vec feet,Block target,EtherwarpWorldSnapshot world,EtherwarpRules rules,BooleanSupplier stop) {
        var landing=landings.validate(target,world,rules);
        if(!landing.valid()) return new Result(null,landing.rejection(),0);
        Vec eye=rules.eyeAt(feet);
        Box targetCell=Box.FULL.move(target.origin());
        double dx=Math.max(targetCell.x0()-eye.x(),Math.max(0,eye.x()-targetCell.x1()));
        double dy=Math.max(targetCell.y0()-eye.y(),Math.max(0,eye.y()-targetCell.y1()));
        double dz=Math.max(targetCell.z0()-eye.z(),Math.max(0,eye.z()-targetCell.z1()));
        if(Math.sqrt(dx*dx+dy*dy+dz*dz)>rules.range()+1e-9) return new Result(null,"Out of range",0);
        var shapes=rules.shapeTargeting()?world.get(target).outline():List.of(Box.FULL);
        int rays=0;boolean unknown=false;
        // Cover every face before refining one face. This also makes a cheap graph pass useful.
        for(Box b:shapes) for(int axis=0;axis<3;axis++) for(int side=0;side<2;side++) {
            if(stop.getAsBoolean()||rays>=rules.visibilityBudget()) return new Result(null,"Visibility sampling incomplete",rays);
            Vec point=facePoint(target,b,axis,side==0?b.min(axis):b.max(axis),.5,.5);
            Rotation rot=Geometry.aim(eye,point);rays++;
            Hit hit=trace(eye,rot.direction(),world,rules);unknown|=hit.unknown;
            if(target.equals(hit.block)&&!hit.unknown) return new Result(new Aim(target,hit.point,rot,landing.feet(),eye),null,rays);
        }
        // Face-interior samples include near edges/corners, never just the center.
        double[] samples={.5,.02,.98,.2,.8};
        for(Box b:shapes) for(int axis=0;axis<3;axis++) for(int side=0;side<2;side++) {
            double plane=side==0?b.min(axis):b.max(axis);
            for(double u:samples) for(double v:samples) {
                if(stop.getAsBoolean()) return new Result(null,"Search interrupted",rays);
                if(rays>=rules.visibilityBudget()) return new Result(null,"Visibility sampling incomplete",rays);
                Vec point=facePoint(target,b,axis,plane,u,v);Rotation rot=Geometry.aim(eye,point);rays++;
                Hit hit=trace(eye,rot.direction(),world,rules);unknown|=hit.unknown;
                if(target.equals(hit.block)&&!hit.unknown) return new Result(new Aim(target,hit.point,rot,landing.feet(),eye),null,rays);
            }
        }
        // Project obstruction vertices to the target faces to find gaps missed by a fixed grid.
        int boundaryLimit=rays+(rules.visibilityBudget()-rays)/2;
        for(Vec point:new EtherwarpVisibility().boundaryCandidates(eye,target,world,rules,stop)) {
            if(stop.getAsBoolean()||rays>=boundaryLimit) break;
            Rotation rot=Geometry.aim(eye,point);rays++;
            Hit hit=trace(eye,rot.direction(),world,rules);unknown|=hit.unknown;
            if(target.equals(hit.block)&&!hit.unknown) return new Result(new Aim(target,hit.point,rot,landing.feet(),eye),null,rays);
        }
        // Adaptive face subdivision is a stronger fallback, not an exact visibility proof.
        // Interleaved breadth-first cells cover every face before refining a single one deeply.
        record Patch(Box box,int axis,double plane,double u,double v,double size) {}
        ArrayDeque<Patch> queue=new ArrayDeque<>();
        for(Box b:shapes) for(int a=0;a<3;a++) for(int s=0;s<2;s++) queue.add(new Patch(b,a,s==0?b.min(a):b.max(a),0,0,1));
        while(!queue.isEmpty()&&rays<rules.visibilityBudget()&&!stop.getAsBoolean()) {
            Patch p=queue.removeFirst();double half=p.size/2;
            Rotation rot=Geometry.aim(eye,facePoint(target,p.box,p.axis,p.plane,p.u+half,p.v+half));rays++;
            Hit hit=trace(eye,rot.direction(),world,rules);unknown|=hit.unknown;
            if(target.equals(hit.block)&&!hit.unknown) return new Result(new Aim(target,hit.point,rot,landing.feet(),eye),null,rays);
            if(p.size>1.0/1024) for(int u=0;u<2;u++) for(int v=0;v<2;v++)
                queue.addLast(new Patch(p.box,p.axis,p.plane,p.u+u*half,p.v+v*half,half));
        }
        return new Result(null,unknown?"Unknown terrain on targeting rays":"Visibility unresolved (finite sampling)",rays);
    }
    private Vec facePoint(Block target,Box b,int axis,double plane,double u,double v) {
        double[] p=new double[3];p[axis]=plane;
        int a=(axis+1)%3,c=(axis+2)%3;
        p[a]=b.min(a)+(b.max(a)-b.min(a))*u;p[c]=b.min(c)+(b.max(c)-b.min(c))*v;
        // Aim just inside the target so float rotations do not stop on a voxel boundary.
        double mid=(b.min(axis)+b.max(axis))/2;p[axis]+=(mid-plane)*1e-5;
        return target.origin().add(new Vec(p[0],p[1],p[2]));
    }
}
