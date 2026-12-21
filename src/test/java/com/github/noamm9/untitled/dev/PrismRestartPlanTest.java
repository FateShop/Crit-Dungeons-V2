package com.github.noamm9.untitled.dev;

import java.nio.file.*;
import java.util.*;

public final class PrismRestartPlanTest {
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    public static void run() {
        Path temp=null;
        try {
            temp=Files.createTempDirectory("crits-restart-test-");
            Path root=temp.resolve("Prism Data With Spaces"),instance=root.resolve("instances/26.2"),game=instance.resolve("minecraft");
            Files.createDirectories(game);Files.writeString(instance.resolve("instance.cfg"),"name=Not the instance ID\n");
            Path exe=temp.resolve("Prism Program With Spaces/prismlauncher.exe");Files.createDirectories(exe.getParent());Files.writeString(exe,"");
            var plan=PrismRestartPlan.resolve(game,exe);
            check(plan.instanceId().equals("26.2")&&plan.dataRoot().equals(root),"Use actual folder ID and data root, not display name");
            check(PrismRestartPlan.resolve(instance.resolve(".minecraft"),exe).instanceId().equals("26.2"),"Support Prism's alternate game-folder name");
            var args=plan.helperArguments(Path.of("powershell.exe"),temp.resolve("helper file.ps1"),42,temp.resolve("log"),temp.resolve("ready"),temp.resolve("go"),true,false);
            check(args.contains(root.toString())&&args.contains(exe.toString()),"Preserve paths with spaces as separate process arguments");
            check(args.contains("-Hypixel")&&!args.contains("-ValidateOnly"),"Explicit Hypixel restart includes only the intended mode");
            var validation=plan.helperArguments(Path.of("powershell.exe"),temp.resolve("helper.ps1"),42,temp.resolve("log"),temp.resolve("ready"),temp.resolve("go"),false,true);
            check(validation.contains("-ValidateOnly")&&!validation.contains("-Hypixel"),"Validation must not request a game restart or server join");
            boolean bad=false;try{PrismRestartPlan.resolve(temp.resolve("minecraft"),exe);}catch(IllegalArgumentException expected){bad=true;}
            check(bad,"Refuse an arbitrary game directory");
            bad=false;try{PrismRestartPlan.resolve(game,temp.resolve("powershell.exe"));}catch(IllegalArgumentException expected){bad=true;}
            check(bad,"Refuse a non-Prism executable");
            bad=false;try{PrismRestartPlan.resolve(root.resolve("instances/missing/minecraft"),exe);}catch(IllegalArgumentException expected){bad=true;}
            check(bad,"Refuse missing instance metadata");
            bad=false;try{plan.helperArguments(Path.of("ps"),temp.resolve("s"),0,temp.resolve("l"),temp.resolve("r"),temp.resolve("g"),false,false);}catch(IllegalArgumentException expected){bad=true;}
            check(bad,"Reject invalid process IDs before starting a helper");
            Path unsafe=root.resolve("instances/name with spaces");Files.createDirectories(unsafe);Files.writeString(unsafe.resolve("instance.cfg"),"");
            bad=false;try{PrismRestartPlan.resolve(unsafe.resolve("minecraft"),exe);}catch(IllegalArgumentException expected){bad=true;}
            check(bad,"Unsupported IDs must fail explicitly instead of becoming malformed launcher arguments");
            System.out.println("Prism restart: 10 instance identity, argument isolation, validation-only and rejection checks passed.");
        } catch(Exception e){throw new AssertionError("Prism restart checks failed",e);}
        finally {
            if(temp!=null)try(var paths=Files.walk(temp)) {for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
            catch(Exception e){throw new AssertionError("Could not remove restart test fixtures",e);}
        }
    }
}
