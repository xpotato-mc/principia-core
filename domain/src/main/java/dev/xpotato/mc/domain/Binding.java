package dev.xpotato.mc.domain;

import dev.xpotato.mc.materials.Materials;
import dev.xpotato.mc.materials.ReferenceCatalog;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Item IDs identify specs. Tags alone carry no grade, dimensions or recoverable mass. */
public record Binding(Map<String, String> items, Map<String, String> tags) {
    public Binding {
        items = Map.copyOf(items);
        tags = Map.copyOf(tags);
    }

    private static Map<String, String> commonTags() {
        var tags = new HashMap<String, String>();
        tags.put("c:glass_blocks/colorless", "mat:soda_lime_glass");
        for (var id : Materials.with(Materials.Property.MELTING_POINT)) {
            var material = ReferenceCatalog.catalog().specs().get(id).material();
            tags.put("c:ingots/" + material.substring(4), material);
        }
        tags.put("c:ingots/aluminum", "mat:aluminium");
        return tags;
    }

    public static final Binding DEFAULT = new Binding(
            Map.of("minecraft:paper", "mat:paper_plain",
                   "minecraft:glass", "mat:glass_raw",
                   "minecraft:copper_ingot", "mat:cu_standard"),
            commonTags());

    // Physical examples do not assert an item's grade, mass, moisture or yield.
    private record Example(String spec, String form) {}
    private static final Map<String, Example> EXAMPLES = examples();

    private static Map<String, Example> examples() {
        var result = new HashMap<String, Example>();
        var species = Map.of("alder", "red_alder", "eucalyptus", "jarrah",
                "larch", "european_larch", "red_pine", "japanese_red_pine");
        for (var tree : dev.xpotato.mc.materials.Timber.Species.values()) {
            if (tree == dev.xpotato.mc.materials.Timber.Species.UNSPECIFIED
                    || tree == dev.xpotato.mc.materials.Timber.Species.OAK) continue;
            String name = tree.name().toLowerCase(java.util.Locale.ROOT);
            String spec = "mat:" + species.getOrDefault(name, name) + "_reference";
            for (String prefix : new String[]{"", "stripped_"})
                for (String suffix : new String[]{"log", "wood"})
                    result.put("strata:" + prefix + name + "_" + suffix, new Example(spec, "wood sample, log moisture unknown"));
            for (String suffix : "planks beam panel pillar lattice mosaic mosaic_slab mosaic_stairs slab stairs".split(" "))
                result.put("strata:" + name + "_" + suffix, new Example(spec, "timber sample"));
        }
        Map.of("bedded_limestone", "limestone", "spring_sinter", "travertine",
                "skarn", "skarn", "volcanic_breccia", "volcanic_breccia").forEach((block, rock) -> {
            var example = new Example("mat:" + rock + "_reference", "rock sample");
            for (String suffix : "base slab stairs wall bricks brick_slab brick_stairs brick_wall pillar".split(" "))
                result.put("strata:" + block + (suffix.equals("base") ? "" : "_" + suffix), example);
            for (String suffix : new String[]{"", "_slab", "_stairs", "_wall"})
                result.put("strata:polished_" + block + suffix, example);
            result.put("strata:chiseled_" + block, example);
        });
        for (String id : Materials.with(Materials.Property.MELTING_POINT)) {
            String material = ReferenceCatalog.catalog().specs().get(id).material();
            var example = new Example(id, "element");
            result.put(material, example);
            if (java.util.Set.of("mat:iron", "mat:gold", "mat:copper").contains(material))
                result.put("minecraft:" + material.substring(4) + "_ingot", example);
        }
        // Representative constituents only, never the bulk density or assay of an ore block.
        Map.ofEntries(
                Map.entry("tin", "cassiterite"),
                Map.entry("phosphate", "fluorapatite"),
                Map.entry("bauxite", "gibbsite"),
                Map.entry("zinc", "sphalerite"),
                Map.entry("lead", "galena"),
                Map.entry("silver", "acanthite"),
                Map.entry("nickel", "pentlandite"),
                Map.entry("chromite", "chromite"),
                Map.entry("manganese", "pyrolusite"),
                Map.entry("tungsten", "scheelite"),
                Map.entry("molybdenum", "molybdenite"),
                Map.entry("cobalt", "cobaltite"),
                Map.entry("ilmenite", "ilmenite"),
                Map.entry("lithium", "spodumene"),
                Map.entry("graphite", "graphite"),
                Map.entry("sulfur", "sulfur"),
                Map.entry("fluorite", "fluorite"),
                Map.entry("rock_salt", "halite"),
                Map.entry("potash", "sylvite"),
                Map.entry("gypsum", "gypsum"),
                Map.entry("limestone", "limestone"),
                Map.entry("dolomite", "dolomite"),
                Map.entry("silica_sand", "quartz"),
                Map.entry("kaolin", "kaolinite"),
                Map.entry("feldspar", "orthoclase"),
                Map.entry("mica", "muscovite"),
                Map.entry("ochre", "goethite"),
                Map.entry("platinum", "sperrylite"),
                Map.entry("rare_earth", "monazite_ce"),
                Map.entry("magnesite", "magnesite"),
                Map.entry("zircon", "zircon"),
                Map.entry("garnet", "almandine"),
                Map.entry("corundum", "corundum"),
                Map.entry("beryl", "beryl"),
                Map.entry("borate", "borax"),
                Map.entry("pyrite", "pyrite"),
                Map.entry("chalcopyrite", "chalcopyrite"),
                Map.entry("cinnabar", "cinnabar"),
                Map.entry("uranium", "uraninite"),
                Map.entry("sphalerite", "sphalerite"),
                Map.entry("galena", "galena"),
                Map.entry("saltpeter", "niter")).forEach((ore, mineral) -> {
            var example = new Example("mat:" + mineral + "_reference", "constituent example, ore grade unknown");
            result.put("xpotato_core:" + ore + "_ore", example);
            result.put("xpotato_core:deepslate_" + ore + "_ore", example);
            result.put("xpotato_core:raw_" + ore, example);
            result.put("xpotato_core:raw_" + ore + "_block", example);
        });
        // Older catalogs predate some examples. Do not invent absent properties.
        if (ReferenceCatalog.catalog().revision() < 5)
            result.values().removeIf(e -> Materials.lookup(e.spec(), Materials.Property.DENSITY).isEmpty());
        result.forEach((item, example) -> {
            if (Materials.lookup(example.spec(), Materials.Property.DENSITY).isEmpty())
                throw new IllegalStateException("Missing reference density for " + item + " -> " + example.spec());
        });
        return Map.copyOf(result);
    }

    public static String describe(String item, Result result) {
        String message = switch (result) {
            case Exact exact -> "spec = " + exact.spec();
            case Candidate candidate -> "candidate = " + candidate.material();
            case Status status -> status.name();
        };
        if (result instanceof Status status && status != Status.UNREGISTERED) return message;
        var sample = result instanceof Candidate candidate ? EXAMPLES.get(candidate.material())
                : item.startsWith("mat:") ? null : EXAMPLES.get(item);
        if (sample == null) return message;
        var text = new StringBuilder(result == Status.UNREGISTERED ? "" : message + "\n");
        text.append("reference = ").append(sample.spec()).append(" (").append(sample.form()).append(")");
        for (var property : Materials.Property.values())
            Materials.lookup(sample.spec(), property).ifPresent(value -> text.append("\n")
                    .append(property.id()).append(" = ").append(value.number().toPlainString())
                    .append(" ").append(value.unit()).append(" [").append(value.condition()).append("]"));
        return text.toString();
    }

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
