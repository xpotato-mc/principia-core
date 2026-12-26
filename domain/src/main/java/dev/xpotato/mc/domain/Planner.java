package dev.xpotato.mc.domain;

import dev.xpotato.mc.materials.Catalog;
import java.math.BigDecimal;

/** Plans are local to one server operation. Revalidate before mutation. */
public final class Planner {
    private Planner() {}
    public record Input(long generation, long sequence, String spec, int count, int free, boolean ready) {}
    public record Minimum(String property, String unit, String condition, BigDecimal threshold) {}
    public sealed interface Result permits Plan, Reason {}
    public enum Reason implements Result { UNAVAILABLE, EMPTY, UNKNOWN, INCOMPATIBLE, QUALITY, FULL, STALE }
    public record Plan(long revision, Input expected) implements Result {
        public int consume() { return 1; }
        public int produce() { return 1; }
        public boolean current(Catalog catalog, Input observed) {
            return revision == catalog.revision() && expected.equals(observed);
        }
    }
    public static Result one(Catalog catalog, Input input, Minimum rule) {
        if (!input.ready()) return Reason.UNAVAILABLE;
        if (input.count() < 1) return Reason.EMPTY;
        var v = catalog.lookup(input.spec(), rule.property()).orElse(null);
        if (v == null) return Reason.UNKNOWN;
        if (!v.unit().equals(rule.unit()) || !v.condition().equals(rule.condition()))
            return Reason.INCOMPATIBLE;
        if (v.number().compareTo(rule.threshold()) < 0) return Reason.QUALITY;
        if (input.free() < 1) return Reason.FULL;
        return new Plan(catalog.revision(), input);
    }
}
