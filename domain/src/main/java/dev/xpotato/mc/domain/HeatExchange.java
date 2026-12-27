package dev.xpotato.mc.domain;

import dev.xpotato.mc.materials.ThermalProperties;

/** One passive contact between two finite, lumped bodies. No phase change or elapsed-time replay. */
public final class HeatExchange {
    private HeatExchange() {}

    public record Body(double kelvin, double capacityJPerK) {
        public Body {
            if (!Double.isFinite(kelvin) || kelvin <= 0 ||
                    !Double.isFinite(capacityJPerK) || capacityJPerK <= 0)
                throw new IllegalArgumentException("Invalid thermal body");
        }

        public static Body of(double kelvin, double massKg, ThermalProperties material) {
            return new Body(kelvin, material.heatCapacityJPerK(massKg));
        }
    }

    /** Positive energy flows from first to second. Commit both results together. */
    public record Result(Body first, Body second, double transferredJ) {}

    /** Call once per active contact per tick. The caller owns contact order and load checks. */
    public static Result tick(Body first, Body second, double conductanceWPerK,
                              boolean firstTicking, boolean secondTicking) {
        if (!Double.isFinite(conductanceWPerK) || conductanceWPerK < 0)
            throw new IllegalArgumentException("Invalid conductance");
        double delta = first.kelvin - second.kelvin;
        if (!firstTicking || !secondTicking || delta == 0 || conductanceWPerK == 0)
            return new Result(first, second, 0);

        double small = Math.min(first.capacityJPerK, second.capacityJPerK);
        double large = Math.max(first.capacityJPerK, second.capacityJPerK);
        double equilibrium = small / (1 + small / large);
        double effective = Math.min(conductanceWPerK / 20, equilibrium);
        double energy = delta * effective;
        if (!Double.isFinite(energy)) throw new ArithmeticException("Heat transfer out of range");
        if (energy == 0) return new Result(first, second, 0);
        double a = first.kelvin - energy / first.capacityJPerK;
        double b = second.kelvin + energy / second.capacityJPerK;
        if (effective == equilibrium || (delta > 0 ? a < b : a > b)) {
            // Use the larger body's temperature as baseline to avoid cancellation.
            double shared = first.capacityJPerK >= second.capacityJPerK ? a : b;
            a = b = shared;
        }
        return new Result(new Body(a, first.capacityJPerK), new Body(b, second.capacityJPerK), energy);
    }
}
