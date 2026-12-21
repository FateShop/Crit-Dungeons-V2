package com.github.noamm9.untitled.etherwarp.core;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Occlusion-boundary candidates augment regular samples, especially for narrow slits.
 * This is NOT a complete arrangement/occlusion solver: failed tests remain unresolved.
 */
public final class EtherwarpVisibility {
    public List<Vec> boundaryCandidates(Vec eye,Block target,EtherwarpWorldSnapshot world,EtherwarpRules rules,BooleanSupplier stop) {
        List<Box> blockers=new ArrayList<>();int scanned=0;
        int x0=(int)Math.floor(Math.min(eye.x(),target.x())),x1=(int)Math.ceil(Math.max(eye.x(),target.x()+1));
        int y0=(int)Math.floor(Math.min(eye.y(),target.y())),y1=(int)Math.ceil(Math.max(eye.y(),target.y()+1));
        int z0=(int)Math.floor(Math.min(eye.z(),target.z())),z1=(int)Math.ceil(Math.max(eye.z(),target.z()+1));
        outer:for(int x=x0;x<=x1;x++) for(int y=y0;y<=y1;y++) for(int z=z0;z<=z1;z++) {
            if(stop.getAsBoolean()||++scanned>100_000||blockers.size()>1024) break outer;
            Block p=new Block(x,y,z);if(p.equals(target)) continue;
            var cell=world.get(p);if(!cell.known()||cell.passable()) continue;
            for(Box b:rules.shapeTargeting()?cell.outline():List.of(Box.FULL)) blockers.add(b.move(p.origin()));
        }
        List<Vec> candidates=new ArrayList<>();
        var shapes=rules.shapeTargeting()?world.get(target).outline():List.of(Box.FULL);
        for(Box local:shapes) for(int axis=0;axis<3;axis++) for(int side=0;side<2;side++) {
            if(stop.getAsBoolean()) return candidates;
            Box face=local.move(target.origin());double plane=side==0?face.min(axis):face.max(axis),d=plane-eye.axis(axis);
            if(Math.abs(d)<1e-9) continue;
            int a=(axis+1)%3,b=(axis+2)%3;
            TreeSet<Double> us=new TreeSet<>(),vs=new TreeSet<>();us.add(face.min(a));us.add(face.max(a));vs.add(face.min(b));vs.add(face.max(b));
            for(Box obstruction:blockers) for(int corner=0;corner<8;corner++) {
                double[] v={((corner&1)==0?obstruction.x0():obstruction.x1()),((corner&2)==0?obstruction.y0():obstruction.y1()),((corner&4)==0?obstruction.z0():obstruction.z1())};
                double t=(v[axis]-eye.axis(axis))/d;
                if(t<=1e-7||t>=1) continue;
                double u=eye.axis(a)+(v[a]-eye.axis(a))/t,w=eye.axis(b)+(v[b]-eye.axis(b))/t;
                if(u>face.min(a)&&u<face.max(a)) us.add(u);
                if(w>face.min(b)&&w<face.max(b)) vs.add(w);
            }
            var um=midpoints(us);
            var vm=midpoints(vs);
            // Sort toward the middle but preserve narrow boundary intervals as candidates.
            um.sort(Comparator.comparingDouble(v->Math.abs(v-(face.min(a)+face.max(a))/2)));
            vm.sort(Comparator.comparingDouble(v->Math.abs(v-(face.min(b)+face.max(b))/2)));
            int perFace=0;
            points:for(double u:um) for(double v:vm) {
                double[] p=new double[3];p[axis]=plane+(side==0?1:-1)*1e-6;p[a]=u;p[b]=v;
                candidates.add(new Vec(p[0],p[1],p[2]));
                if(++perFace>=512) break points;
            }
        }
        return candidates;
    }
    private ArrayList<Double> midpoints(TreeSet<Double> bounds) {
        var result=new ArrayList<Double>();Double previous=null;
        for(double value:bounds) {if(previous!=null&&value-previous>1e-8)result.add((value+previous)/2);previous=value;}
        return result;
    }
}
