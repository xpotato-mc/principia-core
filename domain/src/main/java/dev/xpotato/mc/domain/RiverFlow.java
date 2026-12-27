package dev.xpotato.mc.domain;

import dev.xpotato.mc.materials.FlowSection;
import java.util.Objects;
import java.util.Optional;

/** Read-only baseline at one location. Empty means unknown, not still water.
 * Providers are scoped to a single dimension and may not load chunks. */
public record RiverFlow(long basin, double downstreamX, double downstreamZ, FlowSection section) {
    @FunctionalInterface public interface Source {
        Optional<RiverFlow> sample(int x,int y,int z);
    }
    public static final Source UNKNOWN=(x,y,z)->Optional.empty();

    public RiverFlow {
        Objects.requireNonNull(section);
        double norm=Math.hypot(downstreamX,downstreamZ);
        if (!(norm>0) || !Double.isFinite(norm)) throw new IllegalArgumentException("river direction");
        downstreamX/=norm;
        downstreamZ/=norm;
    }
    public double velocityX() { return downstreamX*section.speedMPerS(); }
    public double velocityZ() { return downstreamZ*section.speedMPerS(); }
}
