package com.github.noamm9.untitled.autoclear;

import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;
import static com.github.noamm9.untitled.autoclear.DungeonImpactController.*;

public final class DungeonImpactControllerTest {
    private static int checks;
    private static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    public static void run() {
        var failed=new ImpactFailureCache();var source=new Vec(0,48,0);var endpoint=new Vec(0,51,0);
        failed.reject(source,endpoint,1000);
        check(failed.blocked(source,endpoint,1001),"Unconfirmed movement remains excluded across runner retries");
        check(!failed.blocked(new Vec(2,48,0),endpoint,1001),"A genuinely different source may retry");
        check(!failed.blocked(source,new Vec(2,51,0),1001),"Different destinations remain available");
        check(!failed.blocked(source,endpoint,31000),"Negative evidence expires after terrain/server conditions can change");
        failed.reject(source,endpoint,32000);failed.clear();check(!failed.blocked(source,endpoint,32001),"World change clears failed movement evidence");
        check(useful(20,10,false,3,2),"Full forward Impact should approach ordinary mobs");
        check(useful(9,2,false,3,2),"Shorter collision-limited approach can be useful");
        check(!useful(5,5,false,3,2),"No progress must not consume another movement cast");
        check(!useful(6,8,false,3,2),"Overshooting away from a normal mob must be rejected");
        check(!useful(10,.1,false,3,2),"Avoid landing directly inside the mob");
        check(useful(20,10,true,10,2),"Approach into the miniboss standoff band");
        check(!useful(15,5,true,10,2),"Do not teleport too close to a miniboss");
        check(useful(3,12,true,10,2),"Impact can retreat to a safe standoff");
        check(!useful(7.4,8.5,true,10,2),"A small step across the old boundary must not consume a retreat cast");
        check(useful(7.4,11,true,10,2),"Retreat should open a usable attack window");
        check(!useful(9,19,true,10,2),"Retreat must improve distance from the preferred band");
        check(!useful(Double.NaN,5,false,3,2),"Unknown range cannot authorize a movement cast");
        check(clearingMoveUseful(3,3,5,4),"Orbit while keeping mob within blast range");
        check(clearingMoveUseful(14,4,10,5),"Full forward cast reaches four-block attack range");
        check(clearingMoveUseful(25,15,10,4),"Distant mob needs intermediate progress casts");
        check(!clearingMoveUseful(3,5,7,4),"Do not leave a close mob outside the four-block band");
        check(!clearingMoveUseful(6,5.5,10,4),"Reject a distant orbit without meaningful progress");
        check(!clearingMoveUseful(3,3,.5,4),"Do not label a stationary blast as movement");
        check(!clearingMoveUseful(3,3,12,4),"Reject impossible displacement");
        check(!clearingMoveUseful(Double.NaN,3,2,4),"Unknown target range is invalid");
        check(!clearingMoveUseful(4,0,4,4),"Do not land inside mob");
        check(safeDrop(0)&&safeDrop(3),"Ground and bounded air endpoints can be used");
        check(!safeDrop(3.01)&&!safeDrop(-1)&&!safeDrop(Double.NaN),"Reject long drops and invalid geometry");
        var controller=new DungeonImpactController();var destination=new Vec(10,69,0);
        check(controller.state()==State.IDLE,"Starts idle");controller.begin(destination,1000);
        check(controller.poll(1100)==State.WAITING,"Local prediction alone must not confirm a teleport");
        boolean blocked=false;try{controller.begin(destination,1100);}catch(IllegalStateException expected){blocked=true;}
        check(blocked,"Must not queue a second cast while waiting");
        check(controller.confirm(1,new Vec(10,69.05,0)),"Server landing confirmation should accept the normal height offset");
        check(controller.state()==State.CONFIRMED,"Server confirmation releases the action gate");
        controller.clear();controller.begin(new Vec(20,69,0),1200);
        check(!controller.confirm(1,destination)&&controller.state()==State.WAITING,"Duplicate prior confirmation must not advance the next cast");
        check(controller.poll(2700)==State.TIMED_OUT,"No confirmation must time out without retrying");
        check(!controller.confirm(2,new Vec(20,69,0)),"Late confirmation after timeout cannot restart the run");
        controller.reset();controller.begin(destination,3000);controller.confirm(3,new Vec(2,69,0));
        check(controller.state()==State.DIVERGED,"Wrong server landing must stop instead of assuming progress");
        controller.reset();check(!controller.confirm(4,destination)&&controller.state()==State.IDLE,"Stop/world reset ignores late packets");
        System.out.println("Wither Impact movement: "+checks+" checks passed.");
    }
}
