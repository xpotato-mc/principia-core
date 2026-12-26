package dev.xpotato.mc;

import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.domain.Binding.*;
import dev.xpotato.mc.materials.Catalog;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;

final class BindingTest {
    private static void check(Object expected, Object actual) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError("expected " + expected + ", got " + actual);
    }

    static void run(Catalog catalog) {
        var rules = Binding.DEFAULT;
        check("mat:paper", catalog.specs().get(Binding.WASHED_PAPER).material());
        check(new Exact(Binding.WASHED_PAPER), Binding.stored("minecraft:paper", Binding.WASHED_PAPER, false));
        check(Status.UNKNOWN_SPEC, Binding.stored("minecraft:paper", "mat:future", false));
        check(Status.UNKNOWN_SPEC, Binding.stored("minecraft:paper", "mat:paper_plain", false));
        check(Status.UNSUPPORTED_STATE, Binding.stored("minecraft:paper", Binding.WASHED_PAPER, true));
        check(Status.UNSUPPORTED_STATE, Binding.stored("minecraft:glass", Binding.WASHED_PAPER, false));
        for (var entry : rules.items().entrySet()) {
            check(true, catalog.specs().containsKey(entry.getValue()));
            check(new Exact(entry.getValue()), rules.resolve(entry.getKey(), false, tag -> {
                throw new AssertionError("exact match must not consult tags");
            }));
        }
        for (String material : rules.tags().values())
            check(true, catalog.specs().values().stream().anyMatch(spec -> spec.material().equals(material)));
        check(Status.UNSUPPORTED_STATE, rules.resolve("minecraft:paper", true, tag -> true));
        check(Status.UNSUPPORTED_STATE, rules.resolve("other:ingot", true, tag -> true));
        var tags = new HashSet<String>();
        String id = "other:copper_ingot";
        check(Status.UNREGISTERED, rules.resolve(id, false, tags::contains));
        tags.add("c:ingots/copper");
        check(new Candidate("mat:copper"), rules.resolve(id, false, tags::contains));
        tags.add("c:glass_blocks/colorless");
        check(Status.CONFLICT, rules.resolve(id, false, tags::contains));
        tags.remove("c:ingots/copper");
        check(new Candidate("mat:soda_lime_glass"), rules.resolve(id, false, tags::contains));
        var aliases = new Binding(Map.of(), Map.of("a:x", "mat:copper", "b:y", "mat:copper"));
        check(new Candidate("mat:copper"), aliases.resolve(id, false, tag -> true));
        check(Status.UNREGISTERED, rules.resolve("minecraft:stone", false, tag -> false));
        System.out.println("Binding checks passed");
    }
}
