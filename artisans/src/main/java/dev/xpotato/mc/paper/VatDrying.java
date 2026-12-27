package dev.xpotato.mc.paper;

import dev.xpotato.mc.domain.Atmosphere;
import dev.xpotato.mc.domain.HeatExchange;
import dev.xpotato.mc.domain.TimedJob;
import java.util.Optional;

/** Work checkpoints are part of the saved elapsed count. No wall clock or bonus debt. */
public final class VatDrying {
    private VatDrying() {}

    // One reference contact at 15 C, calibrated for gameplay. It estimates drying
    // potential; it does not supply heat to the world or simulate evaporation.
    private static final HeatExchange.Body WET_SAMPLE = new HeatExchange.Body(288.15, 100);
    private static final int STRIDE = 25;

    public static boolean due(TimedJob job) {
        return !job.paused() && job.phase() == TimedJob.Phase.SECOND && job.recipe().revision() == 2
                && (job.elapsed() - job.recipe().firstTicks()) % STRIDE == 0;
    }

    public static int bonus(Atmosphere air) {
        var ambient = new HeatExchange.Body(air.kelvin(), 1000);
        double joules = HeatExchange.tick(ambient, WET_SAMPLE, 10, true, true).transferredJ();
        double warmth = Math.clamp(joules / 7.5, 0., 1.);
        double dryness = Math.clamp((.75 - air.relativeHumidity()) / .40, 0., 1.);
        return (int) Math.round(5 * warmth * dryness);
    }

    public static boolean advance(TimedJob job, boolean active, Optional<Atmosphere> air) {
        if (!active) return false;
        int extra = due(job) && air.isPresent() ? bonus(air.get()) : 0;
        if (!job.advance(true)) return false;
        for (int i = 0; i < extra; i++) job.advance(true);
        return true;
    }
}
