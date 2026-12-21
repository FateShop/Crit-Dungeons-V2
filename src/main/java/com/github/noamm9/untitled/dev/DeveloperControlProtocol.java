package com.github.noamm9.untitled.dev;

import java.time.Instant;
import java.util.*;

/** A short-lived local lease and fixed actions, never arbitrary server chat or shell commands. */
public final class DeveloperControlProtocol {
    public static final Set<String> ACTIONS=Set.of("status","restart","restart-hypixel","restart-check",
        "connect-hypixel","skyblock","dungeon-hub","queue-m3","ready","blood-start","stop");
    public static String validate(String id,String action,String issuedAt,String build,String currentBuild,long now,long leaseUntil) {
        if(leaseUntil<=now||leaseUntil-now>7_200_000)return "Developer control is not armed with a valid two-hour-or-shorter lease";
        try {if(!UUID.fromString(id).toString().equals(id))return "Invalid request ID";}catch(Exception e){return "Invalid request ID";}
        if(!ACTIONS.contains(action))return "Unsupported developer action";
        if(!Objects.equals(build,currentBuild))return "Request build differs from the running build";
        try {long age=now-Instant.parse(issuedAt).toEpochMilli();if(age< -5000||age>60000)return "Request expired or from the future";}
        catch(Exception e){return "Invalid request timestamp";}
        return null;
    }
}
