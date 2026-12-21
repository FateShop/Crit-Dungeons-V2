package com.github.noamm9.untitled.dev;

import java.time.Instant;
import java.util.UUID;

public final class DeveloperControlProtocolTest {
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    public static void run() {
        check(M3TrialPolicy.qualifies(44999,true,false),"Complete camp under 45 seconds qualifies");
        check(!M3TrialPolicy.qualifies(45000,true,false),"Exactly 45 seconds is not under 45");
        check(!M3TrialPolicy.qualifies(-1,true,false),"Watcher clear without an observed camp start is not success");
        check(!M3TrialPolicy.qualifies(20000,false,false),"Starting camp without Watcher completion is not success");
        check(!M3TrialPolicy.qualifies(20000,true,true),"Death or kick invalidates an otherwise fast camp");
        long now=1_800_000_000_000L;String id=UUID.randomUUID().toString(),time=Instant.ofEpochMilli(now).toString();
        for(String action:DeveloperControlProtocol.ACTIONS)
            check(DeveloperControlProtocol.validate(id,action,time,"build","build",now,now+3600000)==null,"Allowed fixed action rejected");
        check(DeveloperControlProtocol.validate(id,"status",time,"build","build",now,0)!=null,"No lease must disable command dispatch");
        check(DeveloperControlProtocol.validate(id,"status",time,"build","build",now,now+7200001)!=null,"An unbounded lease must be rejected");
        check(DeveloperControlProtocol.validate(id,"powershell; shutdown",time,"build","build",now,now+1000)!=null,"Never accept arbitrary shell or chat commands");
        check(DeveloperControlProtocol.validate("../other","restart",time,"build","build",now,now+1000)!=null,"Request IDs cannot become path traversal");
        check(DeveloperControlProtocol.validate(id,"restart",time,"old","new",now,now+1000)!=null,"Old-build requests must not affect a new process");
        check(DeveloperControlProtocol.validate(id,"restart",Instant.ofEpochMilli(now-60001).toString(),"build","build",now,now+1000)!=null,"Expired requests must not execute");
        check(DeveloperControlProtocol.validate(id,"restart",Instant.ofEpochMilli(now+5001).toString(),"build","build",now,now+1000)!=null,"Future requests must not execute");
        check(DeveloperControlProtocol.validate(id,"restart","invalid","build","build",now,now+1000)!=null,"Invalid timestamps must not execute");
        System.out.println("Developer control: fixed actions, lease expiry, stale builds, timestamp bounds and input rejection passed.");
    }
}
