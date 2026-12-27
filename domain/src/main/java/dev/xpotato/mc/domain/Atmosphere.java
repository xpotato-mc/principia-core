package dev.xpotato.mc.domain;

import dev.xpotato.mc.materials.Air;

/** Immutable SI measurement. No dimension, biome or loader lookups in the domain. */
public record Atmosphere(long tick, double kelvin, double pressurePa, double relativeHumidity,
                         double eastMps, double upMps, double southMps) {
    public Atmosphere {
        if (tick<0 || !Double.isFinite(kelvin) || kelvin<=0 || !Double.isFinite(pressurePa) || pressurePa<=0
                || !Double.isFinite(relativeHumidity) || relativeHumidity<0 || relativeHumidity>1
                || !Double.isFinite(eastMps) || !Double.isFinite(upMps) || !Double.isFinite(southMps))
            throw new IllegalArgumentException("Invalid atmosphere");
    }

    public double horizontalSpeedMps() { return Math.hypot(eastMps,southMps); }

    /** Only callers that need density pay for saturation pressure. */
    public double airDensityKgPerM3() {
        double c=kelvin-273.15;
        if (c < -40 || c > 50) throw new IllegalStateException("Outside game air approximation");
        double vapour=relativeHumidity*610.94*Math.exp(17.625*c/(243.04+c));
        return Air.densityKgPerM3(kelvin,pressurePa,vapour);
    }
}
