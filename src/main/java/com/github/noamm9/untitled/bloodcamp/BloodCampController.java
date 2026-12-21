package com.github.noamm9.untitled.bloodcamp;

/** Pure sequencing boundary. Required actions need observed acknowledgements. Optional crowd control may be explicitly bypassed by its runtime policy. */
public final class BloodCampController {
    public enum Phase { IDLE, PILLAR, TIMER, LOADOUT, FLUX, RAGNAROK,
        INITIAL, PORTAL_WAIT, WAVES, SCORE, ENTER, DONE, FAILED }
    public static boolean initialCleared(boolean observed,int unconfirmed,int loadedAlive,long quietMillis) {
        return observed&&unconfirmed==0&&loadedAlive==0&&quietMillis>=500;
    }
    public static final int RAGNAROK_TRIGGER_TICKS=120; // six server seconds
    public enum TimerAction { WAIT, PREPARE, INVALID, LATE }
    private Phase phase = Phase.IDLE;
    private long entered;
    private boolean prepared;
    private boolean entryRequested;
    private Long previousTicks;
    public Phase phase() { return phase; }
    public long entered() { return entered; }
    public boolean active() { return phase != Phase.IDLE && phase != Phase.DONE && phase != Phase.FAILED; }
    public void start(long now) { prepared=false; entryRequested=false; previousTicks=null; set(Phase.PILLAR,now); }
    /** Score readiness alone does not mean the portal movement has actually started. */
    public boolean requestEntry() {
        if (phase!=Phase.ENTER || entryRequested) return false;
        entryRequested=true; return true;
    }
    public boolean canConfirmEntry(boolean connected) {
        return connected && phase==Phase.ENTER && entryRequested;
    }
    private void set(Phase next,long now) { phase=next; entered=now; }
    public void stop(boolean success,long now) { set(success?Phase.DONE:Phase.FAILED,now); }
    public TimerAction timer(Long remaining) {
        if(phase!=Phase.TIMER)return TimerAction.WAIT;
        if (remaining==null || remaining<0 || (previousTicks!=null && remaining>previousTicks+2)) return TimerAction.INVALID;
        Long previous=previousTicks; previousTicks=remaining;
        if (prepared) return TimerAction.WAIT;
        // Observe the approach to the threshold. Starting below it cannot prove enough preparation time.
        if (previous==null && remaining<RAGNAROK_TRIGGER_TICKS) return TimerAction.LATE;
        if (remaining<=RAGNAROK_TRIGGER_TICKS && (previous==null || previous>RAGNAROK_TRIGGER_TICKS)) {
            if (remaining<RAGNAROK_TRIGGER_TICKS-10) return TimerAction.LATE;
            prepared=true; return TimerAction.PREPARE;
        }
        return TimerAction.WAIT;
    }
    public boolean acknowledge(Phase expected,long now) {
        if (phase!=expected || !active()) return false;
        Phase next=switch (phase) {
            case PILLAR -> Phase.LOADOUT; case LOADOUT -> Phase.FLUX;
            case TIMER -> prepared?Phase.RAGNAROK:Phase.TIMER;
            case FLUX -> Phase.TIMER; case RAGNAROK -> Phase.INITIAL;
            case INITIAL -> Phase.PORTAL_WAIT; case PORTAL_WAIT -> Phase.WAVES;
            case ENTER -> Phase.DONE; default -> phase;
        };
        if (next==phase) return false;
        set(next,now); return true;
    }
    public boolean resumeGroup(long now){if(phase!=Phase.WAVES)return false;set(Phase.INITIAL,now);return true;}
    public void encounter(boolean initialObserved,boolean initialDefeated,boolean complete,long now) {
        if (phase==Phase.INITIAL && initialObserved && initialDefeated) acknowledge(Phase.INITIAL,now);
        // An empty wave is never completion. Travel to the waiting spot must finish first.
        if (phase==Phase.WAVES && complete) set(Phase.SCORE,now);
    }
    public boolean portal(boolean complete,String floor,Integer score,boolean ready,long now) {
        int threshold=threshold(floor);
        if (phase!=Phase.SCORE || !complete || threshold<0 || score==null || score<threshold || !ready) return false;
        set(Phase.ENTER,now); return true;
    }
    public static int threshold(String floor) {
        if (floor==null || !floor.matches("[FM][1-7]")) return -1;
        return floor.charAt(1)<='3'?270:300;
    }
    /** Same clockwise coordinate convention as Noamm ScanUtils.rotate; doubles retain recorded fractions. */
    public record Point(double x,double y,double z) {
        public boolean finite() { return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z); }
        public Point rotate(int degrees) {
            return switch (Math.floorMod(degrees,360)) {
                case 0 -> this; case 90 -> new Point(z,y,-x); case 180 -> new Point(-x,y,-z);
                case 270 -> new Point(-z,y,x); default -> throw new IllegalArgumentException("Non-cardinal rotation");
            };
        }
        public Point world(double ox,double oz,int noammRotation) {
            Point p=rotate(360-noammRotation); return new Point(p.x+ox,p.y,p.z+oz);
        }
        public Point relative(double ox,double oz,int noammRotation) {
            return new Point(x-ox,y,z-oz).rotate(noammRotation);
        }
        /** A block origin identifies a cell; rotate continuous positions around that cell's center. */
        public Point worldFromBlockOrigin(double ox,double oz,int noammRotation) {
            return world(ox+.5,oz+.5,noammRotation);
        }
        public Point relativeToBlockOrigin(double ox,double oz,int noammRotation) {
            return relative(ox+.5,oz+.5,noammRotation);
        }
    }
}
