package dev.xpotato.mc.neoforge;

// Generated from tools/minerals.txt by tools/ore_generation.py.
final class MineralIndex {
    record Entry(String id, String family, int offset, int weight) {}
    static final java.util.List<Entry> ALL = java.util.List.of(
        new Entry("tin", "granite", 0, 100),
        new Entry("phosphate", "sediment", 0, 100),
        new Entry("bauxite", "weathered", 0, 31),
        new Entry("zinc", "hydrothermal", 0, 33),
        new Entry("lead", "hydrothermal", 33, 100),
        new Entry("silver", "hydrothermal", 33, 16),
        new Entry("nickel", "mafic", 0, 22),
        new Entry("chromite", "mafic", 22, 18),
        new Entry("manganese", "sediment", 0, 23),
        new Entry("tungsten", "granite", 0, 9),
        new Entry("molybdenum", "granite", 9, 11),
        new Entry("cobalt", "mafic", 40, 10),
        new Entry("ilmenite", "placer", 0, 17),
        new Entry("lithium", "crystal", 0, 13),
        new Entry("graphite", "metamorphic", 0, 22),
        new Entry("sulfur", "hydrothermal", 49, 20),
        new Entry("fluorite", "hydrothermal", 69, 13),
        new Entry("rock_salt", "evaporite", 0, 26),
        new Entry("potash", "evaporite", 26, 19),
        new Entry("gypsum", "evaporite", 45, 22),
        new Entry("limestone", "carbonate", 0, 41),
        new Entry("dolomite", "carbonate", 41, 27),
        new Entry("silica_sand", "placer", 17, 33),
        new Entry("kaolin", "weathered", 31, 22),
        new Entry("feldspar", "crystal", 13, 19),
        new Entry("mica", "crystal", 32, 17),
        new Entry("ochre", "weathered", 53, 16),
        new Entry("platinum", "mafic", 50, 5),
        new Entry("rare_earth", "crystal", 49, 10),
        new Entry("magnesite", "metamorphic", 22, 17),
        new Entry("zircon", "placer", 50, 10),
        new Entry("garnet", "metamorphic", 39, 12),
        new Entry("corundum", "metamorphic", 51, 8),
        new Entry("beryl", "crystal", 59, 8),
        new Entry("borate", "evaporite", 67, 11));
}
