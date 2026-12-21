package com.github.noamm9.untitled.etherwarp.core;

import com.google.gson.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import static com.github.noamm9.untitled.etherwarp.core.Geometry.*;

/** Reproduce captured geometry without Minecraft or a network connection. */
public final class EtherwarpFixtureReplay {
    public static void selfTest() {
        var gson=new Gson();var carpet=new EtherwarpWorldSnapshot.Cell(true,false,true,List.of(Box.FULL),List.of(Box.FULL),true,false);
        var world=new EtherwarpWorldSnapshot(new Block(-2,64,-3),2,1,2,new short[]{0,1,2,3},
            List.of(EtherwarpWorldSnapshot.Cell.AIR,EtherwarpWorldSnapshot.Cell.UNKNOWN,carpet,
                new EtherwarpWorldSnapshot.Cell(true,false,true,List.of(Box.FULL),List.of(Box.FULL),false,true)),99)
            .withLandingExclusions(List.of(new Box(-2,65,-3,-1,67,-2)));
        var restored=gson.fromJson(gson.toJson(world),EtherwarpWorldSnapshot.class);
        for(int x=-2;x<0;x++)for(int z=-3;z<-1;z++)if(!world.get(new Block(x,64,z)).equals(restored.get(new Block(x,64,z))))throw new AssertionError("Terrain replay changed a cell");
        if(restored.revision!=99||restored.cellCount()!=4||!restored.get(new Block(99,64,99)).equals(EtherwarpWorldSnapshot.Cell.UNKNOWN)||!restored.landingExcluded(new Box(-2,65,-3,-1,66,-2)))throw new AssertionError("Terrain replay lost bounds or dynamic exclusions");
        System.out.println("Terrain fixture replay: palette, shapes, unknown cells, carpet/slime and NPC exclusion round-trip passed");
        try(var stream=EtherwarpFixtureReplay.class.getResourceAsStream("/etherwarp/diagonal-blocked.json.gz")) {
            if(stream==null)throw new AssertionError("Missing live-room regression fixture");
            try(var reader=new InputStreamReader(new GZIPInputStream(stream))) {
                var route=replay(JsonParser.parseReader(reader).getAsJsonObject(),"live-diagonal-regression");
                if(route.steps().isEmpty())throw new AssertionError("Dense room grid must refine through off-grid turn witnesses");
            }
        } catch(IOException e){throw new AssertionError(e);}
    }
    public static void main(String[] args)throws Exception {
        var gson=new Gson();JsonObject data;
        try(var reader=new InputStreamReader(new GZIPInputStream(Files.newInputStream(Path.of(args[0]))))){data=JsonParser.parseReader(reader).getAsJsonObject();}
        replay(data,args[0]);
    }
    private static EtherwarpPathSearch.Route replay(JsonObject data,String label) {
        var gson=new Gson();
        var world=gson.fromJson(data.get("world"),EtherwarpWorldSnapshot.class);
        var start=gson.fromJson(data.get("start"),Vec.class);var goal=gson.fromJson(data.get("goal"),Block.class);
        var rules=gson.fromJson(data.get("rules"),EtherwarpRules.class);
        var layout=gson.fromJson(data.get("layout"),EtherwarpPortalPlanner.Layout.class);
        var scores=new LinkedHashMap<Block,Double>();
        for(var e:data.getAsJsonArray("scores")){var o=e.getAsJsonObject();scores.put(gson.fromJson(o.get("block"),Block.class),o.get("score").getAsDouble());}
        long began=System.nanoTime();var result=EtherwarpDungeonSearch.search(start,goal,world,rules,layout,scores,600,20000,()->false);
        System.out.println("fixture="+label+" build="+data.get("build")+" start="+start+" goal="+goal+" cells="+world.cellCount());
        System.out.println("ms="+(System.nanoTime()-began)/1000000+" status="+result.route().status()+" steps="+result.route().steps().size()+" expanded="+result.route().expanded()+" rays="+result.route().rays());
        if(!result.route().steps().isEmpty()&&!EtherwarpRouteGuard.validate(result.route().steps(),world,rules))throw new AssertionError("Replay published an invalid edge");
        return result.route();
    }
}
