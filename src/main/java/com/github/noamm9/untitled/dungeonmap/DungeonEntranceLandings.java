package com.github.noamm9.untitled.dungeonmap;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner;
import static com.github.noamm9.untitled.dungeonmap.DungeonRoomLandingSelector.*;

/** Destination-side floor columns near the last doorway on the known room corridor. */
public final class DungeonEntranceLandings {
    public static List<Column> columns(EtherwarpPortalPlanner.Layout layout,String source,String destination) {
        var corridor=EtherwarpPortalPlanner.corridor(source,destination,layout);
        if(corridor.size()<2)return List.of();
        String previous=corridor.get(corridor.size()-2);
        var room=layout.rooms().stream().filter(r->r.id().equals(destination)).findFirst().orElse(null);
        if(room==null)return List.of();
        var columns=new LinkedHashSet<Column>();
        for(var door:layout.doors()) {
            if(!(door.a().equals(previous)&&door.b().equals(destination)||door.b().equals(previous)&&door.a().equals(destination)))continue;
            for(int along=-6;along<=6;along++)for(int across=-2;across<=2;across++) {
                if(along==0)continue;
                int x=door.x()+(door.alongX()?along:across),z=door.z()+(door.alongX()?across:along);
                if(room.tiles().stream().anyMatch(t->x>=t.x()-15&&x<t.x()+16&&z>=t.z()-15&&z<t.z()+16))columns.add(new Column(x,z));
            }
        }
        return List.copyOf(columns);
    }
}
