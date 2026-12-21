package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import static com.github.noamm9.untitled.dungeonmap.DungeonMapLayout.*;

public final class DungeonMapLayoutTest {
    private static int checks;
    private static void check(boolean ok){if(!ok)throw new AssertionError("Dungeon map check "+(checks+1));checks++;}
    private static void near(double actual,double expected){check(Math.abs(actual-expected)<1e-8);}
    private static String id(Cell cell){return cell==null?null:cell.roomId();}
    public static void main(String[] args) {
        RoomTargetDataTest.run();
        SecretRoutePolicyTest.run();
        var source=new ArrayList<>(List.of(new Cell(0,0,"a",true),new Cell(1,0,"a",true),new Cell(2,0,"a",true),
            new Cell(0,1,"a",true),new Cell(0,2,"a",true),new Cell(3,0,null,false),new Cell(4,0,"unknown",false),new Cell(0,4,"b",true)));
        var layout=new DungeonMapLayout(10,20,40,8,source);
        source.clear(); // An immutable frame must survive a subsequent live scanner update.
        near(layout.size(),280);
        var first=layout.bounds(new Cell(0,0,"a",true));near(first.x(),10);near(first.y(),20);near(first.width(),40);
        var connector=layout.bounds(new Cell(1,0,"a",true));near(connector.x(),50);near(connector.width(),8);
        check("a".equals(id(layout.hit(10,20))));check("a".equals(id(layout.hit(55,30))));
        check("a".equals(id(layout.hit(60,40))));check("a".equals(id(layout.hit(30,65))));
        check(layout.hit(75,85)==null); // The empty inside corner of the L is not its bounding-box hitbox.
        check(layout.hit(53,63)==null); // Empty connector intersection.
        check(layout.hit(102,40)==null);check(layout.hit(120,40)==null); // Door and unknown room.
        check(layout.hit(9.99,20)==null);check(layout.hit(10,19.99)==null);
        check(layout.hit(Double.NaN,20)==null);check(layout.hit(Double.POSITIVE_INFINITY,20)==null);
        check("b".equals(id(layout.hit(30,130))));
        var last=new DungeonMapLayout(0,0,40,8,List.of(new Cell(10,10,"last",true)));
        check("last".equals(id(last.hit(279.99,279.99))));check(last.hit(280,279)==null);check(last.hit(279,280)==null);
        check(Gesture.resolve(0,false,false,false)==Gesture.LEFT);
        check(Gesture.resolve(0,true,false,false)==Gesture.SHIFT_LEFT);
        check(Gesture.resolve(0,false,true,false)==Gesture.CTRL_LEFT);
        check(Gesture.resolve(0,true,true,false)==Gesture.CTRL_LEFT);
        check(Gesture.resolve(1,false,false,false)==null);check(Gesture.resolve(0,false,false,true)==null);
        var center=layout.projectWorld(-185,-185,-185,-185);near(center.x(),30);near(center.y(),40);
        var next=layout.projectWorld(-153,-153,-185,-185);near(next.x(),78);near(next.y(),88);
        var door=layout.projectWorld(-169,-185,-185,-185);near(door.x(),54);near(door.y(),40);
        var edge=layout.projectWorld(-200,-200,-185,-185);near(edge.x(),10);near(edge.y(),20);
        // Independent explicit union oracle: never substitute a room's overall bounding rectangle.
        Random random=new Random(71);
        for(int i=0;i<1000;i++) {
            double x=random.nextDouble()*300, y=random.nextDouble()*300;
            boolean a=(x>=10&&x<98&&y>=20&&y<60)||(x>=10&&x<50&&y>=60&&y<108);
            boolean b=x>=10&&x<50&&y>=116&&y<156;
            check(Objects.equals(id(layout.hit(x,y)),a?"a":b?"b":null));
        }
        boolean invalid=false;try{new DungeonMapLayout(0,0,0,8,List.of());}catch(IllegalArgumentException expected){invalid=true;}check(invalid);
        System.out.println("Interactive dungeon map: "+checks+" checks passed (including 1000 independent shape hit tests).");
        DungeonRoomTravelTest.main(args);
    }
}
