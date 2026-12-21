package com.github.noamm9.untitled.autoclear;

import java.util.*;
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec;

/** Combat decisions without Minecraft state, so distance and room boundaries can be verified. */
public final class DungeonClearPolicy {
    private DungeonClearPolicy() {}
    public enum Action { HYPERION, MAGE_BEAM, APPROACH, RETREAT, REPOSITION }
    /** Ordinary enemies may trigger close defense, but must never become room-wide pursuit goals. */
    public static boolean pursuable(boolean starred,double distance) {
        return Double.isFinite(distance)&&distance>=0&&(starred||distance<=5);
    }
    public static boolean rangedThreatName(String name) {
        return name!=null&&plain(name).matches("(?i).*(?:\\bcrypt dreadlord\\b|\\bwithermancer\\b).*" );
    }
    public static boolean defensiveNpcName(String name) {
        return rangedThreatName(name)||name!=null&&plain(name).matches("(?i).*\\bcrypt souleater\\b.*");
    }
    public static boolean pursuable(boolean starred,double distance,boolean ranged) {
        return pursuable(starred,distance)||ranged&&Double.isFinite(distance)&&distance>=0&&distance<=12;
    }
    public static boolean pursuable(boolean starred,double distance,boolean ranged,boolean underPressure) {
        return pursuable(starred,distance)||underPressure&&ranged&&Double.isFinite(distance)&&distance>=0&&distance<=12;
    }
    /** Failed distant targets must not monopolize room coverage; never defer local defense. */
    public static boolean retryApproach(long now,long retryAt,double sourceMoved,double distance) {
        return now>=retryAt||sourceMoved>=4||distance<=6;
    }
    public record Target(int id, Vec position, boolean miniboss, Object room, boolean alive) {}
    /** Half-block deadband around the preferred band's inner edge prevents 7.99/8.01 oscillation. */
    public static double retreatThreshold(double standoff,double band){return Math.max(0,standoff-band-.5);}
    public static boolean retreatLandingUseful(double before,double after,double standoff) {
        return Double.isFinite(before)&&Double.isFinite(after)&&after>=standoff&&after-before>=2&&after<=15;
    }
    /** Escape may sacrifice line of sight/preferred firing distance; it must create real separation. */
    public static boolean escapeLandingUseful(double before,double after) {
        return Double.isFinite(before)&&Double.isFinite(after)&&before>=0&&after>=Math.max(6,before+2)&&after<=18;
    }
    /** Include the player's floor as well as elevated target floors, with bounded work. */
    public static int[] landingFloorYs(double sourceY,double targetY) {
        if(!Double.isFinite(sourceY)||!Double.isFinite(targetY))return new int[0];
        int source=(int)Math.floor(sourceY)-1,target=(int)Math.floor(targetY)-1;
        int low=Math.min(source,target)-3,high=Math.max(source,target)+1;
        if((long)high-low<=32)return java.util.stream.IntStream.rangeClosed(low,high).toArray();
        return java.util.stream.IntStream.concat(java.util.stream.IntStream.rangeClosed(source-3,source+1),
            java.util.stream.IntStream.rangeClosed(target-3,target+1)).distinct().sorted().toArray();
    }
    /** A staging waypoint must create progress while respecting the minimum combat separation. */
    public static boolean stagingLandingUseful(double before,double after,double traveled,double minimumSeparation) {
        return Double.isFinite(before)&&Double.isFinite(after)&&Double.isFinite(traveled)&&
            before>=0&&after>=Math.max(6,minimumSeparation)&&after<=32&&before-after>=2&&traveled>=3;
    }
    public static Target nearest(Collection<Target> targets, Vec player, Object room) {
        if (room == null) return null;
        return targets.stream().filter(t -> t.alive && t.room == room)
            .min(Comparator.comparingDouble(t -> player.distance(t.position))).orElse(null);
    }
    public static Action decide(double distance, boolean miniboss, boolean visible,
                                double hyperionRange, double standoff, double band) {
        if (!Double.isFinite(distance) || distance < 0) return Action.REPOSITION;
        if (!miniboss) return distance <= Math.min(5, hyperionRange) && visible ? Action.HYPERION : Action.APPROACH;
        if (distance < retreatThreshold(standoff,band)) return Action.RETREAT;
        // Preferred standoff chooses a destination; it need not force another teleport while a beam is usable.
        if (distance > 15) return Action.APPROACH;
        return visible ? Action.MAGE_BEAM : Action.REPOSITION;
    }
    public static String plain(String name) { return name.replaceAll("§.", "").strip(); }
    public static boolean starredTag(String name) {
        String clean = plain(name);
        return clean.contains("✯") && healthTag(clean);
    }
    public static boolean healthTag(String name){String clean=plain(name);return clean.endsWith("❤")&&!clean.matches(".*(?:^|\\s)0(?:\\.0+)?[kKmMbB]?❤$");}
    public static boolean felName(String name) {
        return name!=null&&java.util.regex.Pattern.compile("(?:^|\\W)Fels?(?:\\W|$)",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(plain(name)).find();
    }
    public static boolean minibossName(String name) {
        return Set.of("Shadow Assassin", "Lost Adventurer", "Diamond Guy", "Angry Archaeologist", "King Midas").contains(plain(name));
    }
    public static int nametagOffset(String name) { return plain(name).toUpperCase(Locale.ROOT).contains("WITHERMANCER") ? 3 : 1; }
    /** A queued teleport must finish confirmation before changing targets or using another weapon. */
    public static boolean replacePlanningGoal(boolean moving, boolean targetMoved, Action action) {
        return !moving && (targetMoved || action == Action.HYPERION || action == Action.MAGE_BEAM);
    }
    public static boolean ready(long now, long lastAction, long equippedAt, long interval) {
        return now >= lastAction && now - lastAction >= interval && now >= equippedAt;
    }
}
