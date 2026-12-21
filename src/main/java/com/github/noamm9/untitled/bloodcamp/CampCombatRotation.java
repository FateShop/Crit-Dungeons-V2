package com.github.noamm9.untitled.bloodcamp;

import java.util.List;
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point;

/** Two dispatched beams per confirmed landing; maximize distance to the nearest live mob. */
public final class CampCombatRotation {
    public record Stop(int number,Point feet) {}
    private int point=1,shots;private boolean landed;
    public void reset(){point=1;shots=0;landed=false;}
    public int point(){return point;} public int shots(){return shots;}
    public boolean landed(){return landed;} public boolean needsNext(){return landed&&shots>=2;}
    public void arrived(){landed=true;shots=0;}
    public boolean shot(){if(!landed||shots>=2)return false;shots++;return true;}
    public void choose(int next){if(next==point)throw new IllegalArgumentException("Next stop must differ");point=next;shots=0;landed=false;}
    public void reposition(){landed=false;shots=0;}
    public static int farthest(List<Stop> stops,List<Point> mobs,int exclude) {
        if(mobs.isEmpty())return -1;
        int selected=-1;double best=-1;
        for(var stop:stops) {
            if(stop.number()==exclude)continue;
            double nearest=Double.POSITIVE_INFINITY;
            for(var mob:mobs) {
                double dx=stop.feet().x()-mob.x(),dy=stop.feet().y()-mob.y(),dz=stop.feet().z()-mob.z();
                nearest=Math.min(nearest,dx*dx+dy*dy+dz*dz);
            }
            if(nearest>best||nearest==best&&(selected<0||stop.number()<selected)){best=nearest;selected=stop.number();}
        }
        return selected;
    }
}
