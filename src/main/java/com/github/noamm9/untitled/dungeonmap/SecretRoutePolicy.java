package com.github.noamm9.untitled.dungeonmap;

public final class SecretRoutePolicy {
    public enum Result { COMPLETE, WAIT, FAILED }
    public static Result pickup(boolean observedPickup,boolean allRoomSecretsConfirmed,long elapsed) {
        if(observedPickup||allRoomSecretsConfirmed)return Result.COMPLETE;
        return elapsed<10000?Result.WAIT:Result.FAILED;
    }
    public static boolean entireStackTaken(int amount,int count) {return count>0&&amount>=count;}
    public static boolean interaction(boolean serverBlockResponse,boolean serverChestOpened,boolean chest) {
        return serverBlockResponse||(chest&&serverChestOpened);
    }
}
