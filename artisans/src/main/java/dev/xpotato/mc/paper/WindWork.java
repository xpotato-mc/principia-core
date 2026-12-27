package dev.xpotato.mc.paper;

/** A loaded shaft can produce at most one stroke in each 20 tick interval.
 * Yaw tracks the downstream direction in the east/south plane, in radians.
 * Integer thousandths carry over between strokes, never between machines. */
public record WindWork(double yaw, int remainder) {
    public static final WindWork NEW = new WindWork(Double.NaN,0);
    public enum Mode { CALM, BRAKE, ALIGNING, WORKING }
    public record Step(WindWork next,Mode mode,boolean stroke) {}

    public WindWork {
        if (remainder<0 || remainder>=1000 || Double.isInfinite(yaw))
            throw new IllegalArgumentException("Invalid wind shaft state");
    }

    public Step step(double east,double south) {
        double speed=Math.hypot(east,south);
        if (!Double.isFinite(speed) || speed>=16) return new Step(this,Mode.BRAKE,false);
        if (speed<2) return new Step(this,Mode.CALM,false);
        double target=Math.atan2(south,east);
        double delta=Math.IEEEremainder(target-yaw,Math.TAU);
        double next=Double.isNaN(yaw) ? target
                : Math.IEEEremainder(yaw+Math.clamp(delta,-Math.PI/12,Math.PI/12),Math.TAU);
        double axial=speed*Math.cos(target-next);
        if (axial<2) return new Step(new WindWork(next,remainder),Mode.ALIGNING,false);
        double k=Math.min(1,axial/5);
        int work=remainder+(int)Math.round(1000*k*k*k);
        return new Step(new WindWork(next,work%1000),Mode.WORKING,work>=1000);
    }
}
