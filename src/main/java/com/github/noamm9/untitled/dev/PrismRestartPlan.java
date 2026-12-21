package com.github.noamm9.untitled.dev;

import java.nio.file.*;
import java.util.*;

/** Resolve only the running Prism instance; never guess a similarly named instance. */
public record PrismRestartPlan(Path dataRoot,String instanceId,Path launcher) {
    public static PrismRestartPlan resolve(Path gameDirectory,Path launcher) {
        Path game=gameDirectory.toAbsolutePath().normalize();
        if(game.getFileName()==null||!Set.of("minecraft",".minecraft").contains(game.getFileName().toString()))
            throw new IllegalArgumentException("Game directory is not inside a Prism instance");
        Path instance=game.getParent(),instances=instance==null?null:instance.getParent();
        if(instances==null||!instances.getFileName().toString().equals("instances")||instances.getParent()==null)
            throw new IllegalArgumentException("Expected Prism instances/<id>/minecraft layout");
        String id=instance.getFileName().toString();
        if(!id.matches("[A-Za-z0-9._-]+"))throw new IllegalArgumentException("Unsupported Prism instance ID");
        if(!Files.isRegularFile(instance.resolve("instance.cfg")))throw new IllegalArgumentException("Prism instance.cfg is missing");
        Path exe=launcher.toAbsolutePath().normalize();
        if(!exe.getFileName().toString().equalsIgnoreCase("prismlauncher.exe")||!Files.isRegularFile(exe))
            throw new IllegalArgumentException("Prism Launcher executable not found");
        return new PrismRestartPlan(instances.getParent(),id,exe);
    }
    public List<String> helperArguments(Path powershell,Path script,long gamePid,Path log,Path ready,Path go,boolean hypixel,boolean check) {
        if(gamePid<=0)throw new IllegalArgumentException("Invalid game PID");
        var args=new ArrayList<>(List.of(powershell.toString(),"-NoProfile","-NonInteractive","-WindowStyle","Hidden",
            "-File",script.toString(),"-GamePid",Long.toString(gamePid),"-PrismPath",launcher.toString(),
            "-DataRoot",dataRoot.toString(),"-InstanceId",instanceId,"-LogPath",log.toString(),
            "-ReadyPath",ready.toString(),"-GoPath",go.toString()));
        if(hypixel)args.add("-Hypixel");
        if(check)args.add("-ValidateOnly");
        return List.copyOf(args);
    }
}
