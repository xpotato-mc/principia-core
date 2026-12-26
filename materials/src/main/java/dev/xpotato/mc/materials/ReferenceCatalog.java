package dev.xpotato.mc.materials;

import java.math.BigDecimal;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only physical references. No game bindings, synthetic fixtures or network access.
 * Data from the Royal Society of Chemistry Periodic Table, Fact box, accessed 2026-12-27.
 */
public final class ReferenceCatalog {
    private ReferenceCatalog() {}

    private static final Catalog CATALOG;
    private static final Map<String, URI> SOURCES;

    private record Element(int atomicNumber, String symbol, String name,
                           String gramsPerCubicCentimetre, String meltingKelvin) {}

    static {
        var specs = new HashMap<String, Catalog.Spec>();
        var sources = new HashMap<String, URI>();
        for (var e : List.of(
                new Element(13, "al", "aluminium", "2.70", "933.473"),
                new Element(26, "fe", "iron",      "7.87", "1811"),
                new Element(29, "cu", "copper",    "8.96", "1357.77"),
                new Element(50, "sn", "tin",       "7.287", "505.078"),
                new Element(79, "au", "gold",      "19.3", "1337.33"),
                new Element(82, "pb", "lead",      "11.3", "600.612"))) {
            String source = "rsc:" + e.name();
            String spec = "mat:" + e.symbol() + "_reference";
            URI uri = URI.create("https://periodic-table.rsc.org/element/" + e.atomicNumber() + "/" + e.name());
            var density = new BigDecimal(e.gramsPerCubicCentimetre()).movePointRight(3);
            var melting = new BigDecimal(e.meltingKelvin());
            var entry = new Catalog.Spec("mat:" + e.name(), Map.of(
                    "mat:density", new Catalog.Value(density, "kg/m3", "mat:solid_room_temperature", source),
                    "mat:melting_point", new Catalog.Value(melting, "K", "mat:element_phase_transition", source)));
            if (sources.putIfAbsent(source, uri) != null || specs.putIfAbsent(spec, entry) != null)
                throw new IllegalStateException("Duplicate reference " + spec);
        }
        SOURCES = Map.copyOf(sources);
        CATALOG = new Catalog(1, specs);
    }

    /** A shared immutable snapshot. Revisions are local to this catalog. */
    public static Catalog catalog() { return CATALOG; }

    /** Resolves a reference value's source ID to its Fact box, without fetching the page. */
    public static Optional<URI> sourceUrl(String sourceId) {
        return Optional.ofNullable(SOURCES.get(sourceId));
    }
}
