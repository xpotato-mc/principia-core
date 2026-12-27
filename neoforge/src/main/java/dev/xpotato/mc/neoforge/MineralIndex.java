package dev.xpotato.mc.neoforge;

// Generated from tools/minerals.txt by tools/ore_generation.py.
final class MineralIndex {
    enum Form { VEIN, LENS, POCKET, BED, BAR, CAP, RIM, STOCK }
    record Entry(String id, String family, int offset, int weight, int low, int high, int size, Form form) {}
    static final java.util.List<Entry> ALL = java.util.List.of(
        new Entry("tin", "granite", 0, 100, -16, 96, 6, Form.VEIN),
        new Entry("phosphate", "sediment", 0, 100, 24, 80, 7, Form.BED),
        new Entry("bauxite", "weathered", 0, 31, 34, 104, 9, Form.CAP),
        new Entry("zinc", "hydrothermal", 0, 33, -36, 72, 7, Form.VEIN),
        new Entry("lead", "hydrothermal", 33, 100, -48, 48, 5, Form.VEIN),
        new Entry("silver", "hydrothermal", 33, 16, -48, 40, 5, Form.VEIN),
        new Entry("nickel", "mafic", 0, 22, -48, 28, 6, Form.LENS),
        new Entry("chromite", "mafic", 22, 18, -58, 18, 6, Form.LENS),
        new Entry("manganese", "sediment", 0, 23, 0, 72, 7, Form.BED),
        new Entry("tungsten", "granite", 0, 9, -59, 7, 4, Form.VEIN),
        new Entry("molybdenum", "granite", 9, 11, -46, 24, 5, Form.STOCK),
        new Entry("cobalt", "mafic", 40, 10, -60, 0, 4, Form.LENS),
        new Entry("ilmenite", "placer", 0, 17, 16, 72, 7, Form.BAR),
        new Entry("lithium", "crystal", 0, 13, -48, 38, 5, Form.POCKET),
        new Entry("graphite", "metamorphic", 0, 22, -32, 48, 7, Form.LENS),
        new Entry("sulfur", "hydrothermal", 49, 20, -12, 84, 6, Form.VEIN),
        new Entry("fluorite", "hydrothermal", 69, 13, -40, 32, 5, Form.VEIN),
        new Entry("rock_salt", "evaporite", 0, 26, 14, 74, 10, Form.BED),
        new Entry("potash", "evaporite", 26, 19, 0, 58, 8, Form.BED),
        new Entry("gypsum", "evaporite", 45, 22, 8, 74, 8, Form.BED),
        new Entry("limestone", "carbonate", 0, 41, 0, 96, 12, Form.BED),
        new Entry("dolomite", "carbonate", 41, 27, -12, 80, 10, Form.BED),
        new Entry("silica_sand", "placer", 17, 33, 24, 76, 9, Form.BAR),
        new Entry("kaolin", "weathered", 31, 22, 30, 88, 8, Form.CAP),
        new Entry("feldspar", "crystal", 13, 19, -24, 84, 7, Form.POCKET),
        new Entry("mica", "crystal", 32, 17, -8, 88, 6, Form.POCKET),
        new Entry("ochre", "weathered", 53, 16, 24, 90, 6, Form.CAP),
        new Entry("platinum", "mafic", 50, 5, -60, -8, 4, Form.LENS),
        new Entry("rare_earth", "crystal", 49, 10, -55, 16, 5, Form.POCKET),
        new Entry("magnesite", "metamorphic", 22, 17, -24, 60, 7, Form.LENS),
        new Entry("zircon", "placer", 50, 10, 10, 68, 5, Form.BAR),
        new Entry("garnet", "metamorphic", 39, 12, -40, 44, 5, Form.LENS),
        new Entry("corundum", "metamorphic", 51, 8, -48, 18, 4, Form.LENS),
        new Entry("beryl", "crystal", 59, 8, -26, 64, 4, Form.POCKET),
        new Entry("borate", "evaporite", 67, 11, 0, 68, 6, Form.BED),
        new Entry("pyrite", "sulfide", 0, 6, -36, 64, 4, Form.RIM),
        new Entry("chalcopyrite", "sulfide", 0, 6, -36, 64, 6, Form.STOCK),
        new Entry("cinnabar", "hydrothermal", 82, 4, -18, 66, 4, Form.VEIN),
        new Entry("uranium", "sediment", 23, 3, -42, 18, 5, Form.LENS),
        new Entry("sphalerite", "polymetal", 0, 5, -32, 52, 5, Form.STOCK),
        new Entry("galena", "polymetal", 0, 5, -32, 52, 4, Form.RIM));
}
