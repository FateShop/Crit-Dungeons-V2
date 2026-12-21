package com.github.noamm9.untitled.etherwarp.core;

/** Upstream cell targeting is the default. Neither model is certified Hypixel server code. */
public record EtherwarpRules(double range, boolean includeHalfBlocks, boolean shapeTargeting,
                            boolean surfaceLanding, double eyeHeight, double playerWidth,
                            double playerHeight, int visibilityBudget) {
    public EtherwarpRules {
        if(!Double.isFinite(range)||range<=0||range>61||!Double.isFinite(eyeHeight)||eyeHeight<=0||
            !Double.isFinite(playerWidth)||playerWidth<=0||!Double.isFinite(playerHeight)||playerHeight<=0||visibilityBudget<1)
            throw new IllegalArgumentException("Invalid Etherwarp rules");
    }
    /** The route's modeled eye, independent of local camera interpolation or physical sneak key. */
    public Geometry.Vec eyeAt(Geometry.Vec feet) {
        return feet.add(new Geometry.Vec(0,eyeHeight,0));
    }
    /** Automatic use must agree with the pinned live helper, not experimental preview geometry. */
    public EtherwarpRules forExecution() {
        return !shapeTargeting&&!surfaceLanding?this:new EtherwarpRules(range,includeHalfBlocks,false,false,
            eyeHeight,playerWidth,playerHeight,visibilityBudget);
    }
    /** Noamm 1.3.7 adds player.eyeHeight when forceSneak is false. Offset the fallback
     * so the live ray starts at the planner eye. ZeroPingCamera can override this fallback.
     */
    public static Geometry.Vec upstreamFeetForEye(Geometry.Vec eye, double localEyeHeight) {
        return eye.add(new Geometry.Vec(0, -localEyeHeight, 0));
    }
    /** Packet execution validates its own sneak eye; ordinary guidance uses the captured eye. */
    public boolean rejectsEyeHeight(double currentEyeHeight,boolean executing,boolean standingOrCrouching) {
        if(!Double.isFinite(currentEyeHeight)||currentEyeHeight<=0)return true;
        return executing?!standingOrCrouching:Math.abs(currentEyeHeight-eyeHeight)>.02;
    }
    /** Fixed-eye planning (including passive AOTE/AOTV guidance) ignores local stand/crouch transitions. */
    public boolean rejectsLocalPose(double currentEyeHeight,double capturedLocalEye,boolean packetPlan,
                                    boolean searchingOrRunning,boolean standingOrCrouching) {
        if(packetPlan||searchingOrRunning)return rejectsEyeHeight(currentEyeHeight,true,standingOrCrouching);
        return !Double.isFinite(currentEyeHeight)||Math.abs(currentEyeHeight-capturedLocalEye)>.02;
    }
}
