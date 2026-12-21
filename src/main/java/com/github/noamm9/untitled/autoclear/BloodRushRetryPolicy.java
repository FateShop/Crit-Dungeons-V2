package com.github.noamm9.untitled.autoclear;

/** No retry-count cutoff. Backoff bounds traffic while keeping the requested run active. */
public final class BloodRushRetryPolicy {
    private BloodRushRetryPolicy() {}
    public static String rootReason(String reason) {
        String result=reason;
        boolean changed;
        do {
            changed=false;
            for(String prefix:new String[]{"Could not start room clear: ","Blood Rush recovering: "})
                if(result.startsWith(prefix)){result=result.substring(prefix.length());changed=true;}
        } while(changed);
        return result.length()>512?result.substring(0,512):result;
    }
    public static long delay(int attempt) {
        return attempt<=1?1000:attempt==2?2000:attempt==3?4000:5000;
    }
}
