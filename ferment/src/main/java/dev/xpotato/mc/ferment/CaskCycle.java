package dev.xpotato.mc.ferment;

/** V1 block state: zero is empty, 1..60 reserve one mash, 61 holds one base.
 * One scheduled update represents a second. No real-time or offline catch-up. */
public final class CaskCycle {
    private CaskCycle() {}
    public static final int INTERVAL = 20;
    public static final int READY = 61;

    public static int step(int stage, boolean ticking) {
        if (stage < 0 || stage > READY) throw new IllegalArgumentException("Invalid cask state");
        return ticking && stage > 0 && stage < READY ? stage + 1 : stage;
    }
}
