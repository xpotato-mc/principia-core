package dev.xpotato.mc.domain;

import java.util.Map;
import java.util.function.Predicate;

/** Item IDs identify specs. Tags alone carry no grade, dimensions or recoverable mass. */
public record Binding(Map<String, String> items, Map<String, String> tags) {
    public Binding {
        items = Map.copyOf(items);
        tags = Map.copyOf(tags);
    }

    public static final Binding DEFAULT = new Binding(
            Map.of("minecraft:paper", "mat:paper_plain",
                   "minecraft:glass", "mat:glass_raw",
                   "minecraft:copper_ingot", "mat:cu_standard"),
            Map.of("c:ingots/copper", "mat:copper",
                   "c:glass_blocks/colorless", "mat:soda_lime_glass"));

    public sealed interface Result permits Exact, Candidate, Status {}
    public record Exact(String spec) implements Result {}
    public record Candidate(String material) implements Result {}
    public enum Status implements Result { EMPTY, UNREGISTERED, CONFLICT, UNKNOWN_SPEC, UNSUPPORTED_STATE }

    public static final String WASHED_PAPER = "mat:paper_washed";

    /** Explicit component values never fall through to item defaults or tags. */
    public static Result stored(String item, String spec, boolean extraChanges) {
        if (extraChanges) return Status.UNSUPPORTED_STATE;
        if (!WASHED_PAPER.equals(spec)) return Status.UNKNOWN_SPEC;
        return "minecraft:paper".equals(item) ? new Exact(spec) : Status.UNSUPPORTED_STATE;
    }

    /** The predicate must read the current tag snapshot, never cached stack membership. */
    public Result resolve(String item, boolean modified, Predicate<String> hasTag) {
        if (modified) return Status.UNSUPPORTED_STATE;
        String spec = items.get(item);
        if (spec != null) return new Exact(spec);
        String candidate = null;
        for (var rule : tags.entrySet()) {
            if (!hasTag.test(rule.getKey())) continue;
            if (candidate != null && !candidate.equals(rule.getValue())) return Status.CONFLICT;
            candidate = rule.getValue();
        }
        return candidate == null ? Status.UNREGISTERED : new Candidate(candidate);
    }
}
